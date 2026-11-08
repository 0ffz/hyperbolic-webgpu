package me.dvyy.engine.ui

import io.ygdrasil.webgpu.Color
import me.dvyy.engine.buffers.StorageBuffer
import me.dvyy.engine.core.text.Font
import me.dvyy.engine.structs.invoke
import me.dvyy.engine.structs.w
import me.dvyy.engine.structs.x
import me.dvyy.engine.structs.y
import me.dvyy.engine.structs.z
import me.dvyy.generated.shaders.*
import me.dvyy.memorysegment.MemorySegment
import me.dvyy.memorysegment.byteSize
import me.dvyy.memorysegment.copy
import me.dvyy.memorysegment.memorySegmentOf
import kotlin.math.max
import kotlin.math.round

/**
 * Appends [UiQuad]s (rounded rects and MSDF glyphs) to the buffer drawn by [UiRenderer], in draw order.
 * Knows nothing about layout or widgets.
 *
 * Every quad is tagged with the current [anchor] and positioned relative to it. Anchors are placed later
 * (by [TinyGUI]'s layout), and [resolve] then moves every quad by its anchor's position, in place. That lets
 * widgets draw as soon as they're declared, before anyone knows where they'll end up. Anchor 0 sits at the
 * origin, so drawing with it is in screen coordinates. [resolve] also moves the quads of floating nodes' trees after
 * everything below them (see [Layout.rank]), so a popup can be declared inside the widget that opens it.
 *
 * Positions take separate floats rather than vectors so drawing doesn't allocate.
 */
class Canvas(@PublishedApi internal val quads: StorageBuffer<UiQuad>) {
    /** Number of quads drawn this frame. */
    val count: Int get() = quads.size

    /** Anchor that quads drawn from now on are positioned relative to. */
    var anchor = 0

    private var anchors = IntArray(256)

    /** Quads that cover their anchor's whole rect once it's known, instead of being moved by it. */
    private var fills = BooleanArray(256)

    fun begin() {
        quads.clear()
        anchor = 0
    }

    private fun tag(index: Int, anchor: Int, fill: Boolean) {
        if (index >= anchors.size) {
            anchors = anchors.copyOf(anchors.size * 2)
            fills = fills.copyOf(fills.size * 2)
        }
        anchors[index] = anchor
        fills[index] = fill
    }

    private fun isVisible(color: Color, borderColor: Color, borderWidth: Float) =
        color.a != 0.0 || (borderWidth != 0f && borderColor.a != 0.0)

    /** Rounded rect at ([x], [y]) relative to the [anchor]. Returns its index, or -1 if it's invisible and so skipped. */
    fun rect(
        x: Float, y: Float, width: Float, height: Float, color: Color,
        radius: Float = 4f, borderColor: Color = color, borderWidth: Float = 0f,
    ): Int {
        if (!isVisible(color, borderColor, borderWidth)) return -1
        val index = count
        quads.append {
            this.rect(x, y, width, height)
            this.color(color)
            this.borderColor(borderColor)
            this.atlasBounds(0f, 0f, 0f, 0f)
            this.cornerRadius = radius
            this.borderWidth = borderWidth
        }
        tag(index, anchor, fill = false)
        return index
    }

    /** The UI shader rounds corners with an SDF, so a circle is a square rect with radius = half its size. */
    fun circle(centerX: Float, centerY: Float, radius: Float, color: Color, borderColor: Color = color, borderWidth: Float = 0f) =
        rect(centerX - radius, centerY - radius, 2 * radius, 2 * radius, color, radius, borderColor, borderWidth)

    /**
     * Rect covering [anchor]'s whole rect, whose size isn't known until [resolve]. Drawn in order like any other
     * quad, so a fill made before an anchor's contents is its background, and one made after is an overlay.
     */
    fun fill(anchor: Int, color: Color, radius: Float = 4f, borderColor: Color = color, borderWidth: Float = 0f): Int {
        val index = rect(0f, 0f, 0f, 0f, color, radius, borderColor, borderWidth)
        if (index >= 0) tag(index, anchor, fill = true)
        return index
    }

    fun textWidth(text: String, font: Font, size: Float) = textWidth(text, 0, text.length, font, size)

    /** Width of the characters of [text] from [start] until [end], without making a substring. */
    fun textWidth(text: String, start: Int, end: Int, font: Font, size: Float): Float {
        var width = 0.0
        for (i in start until end) width += font.glyph(text[i])?.advance ?: 0.0
        return width.toFloat() * size
    }

    fun lineHeight(font: Font, size: Float) = font.metrics.lineHeight.toFloat() * size

    /** Draws [text] with its top-left at ([x], [y]) relative to the [anchor], one quad per visible glyph. */
    fun text(x: Float, y: Float, text: String, font: Font, size: Float, color: Color) =
        text(x, y, text, 0, text.length, font, size, color)

    /** Draws the characters of [text] from [start] until [end], e.g. one line of wrapped text. */
    fun text(x: Float, y: Float, text: String, start: Int, end: Int, font: Font, size: Float, color: Color) {
        var penX = x
        val baseline = round(y + font.metrics.ascender.toFloat() * size)
        for (i in start until end) penX += glyph(penX, baseline, text[i], font, size, color)
    }

    /**
     * Draws one glyph with its origin at ([x], [baseline]) relative to the [anchor], and returns how far the pen
     * moves after it. Whitespace only moves the pen. Everything that draws text comes down to this.
     */
    fun glyph(x: Float, baseline: Float, char: Char, font: Font, size: Float, color: Color): Float {
        val glyph = font.glyph(char) ?: return 0f
        val advance = glyph.advance.toFloat() * size
        val bounds = glyph.planeBounds ?: return advance
        val atlasWidth = font.atlas.width.toFloat()
        val atlasHeight = font.atlas.height.toFloat()
        val index = count
        quads.append {
            this.rect(
                x + bounds.left.toFloat() * size,
                baseline - bounds.top.toFloat() * size,
                bounds.width.toFloat() * size,
                bounds.height.toFloat() * size,
            )
            this.color(color)
            val atlas = glyph.atlasBounds
            if (atlas != null) this.atlasBounds(
                atlas.left.toFloat() / atlasWidth,
                1f - atlas.top.toFloat() / atlasHeight,
                atlas.width.toFloat() / atlasWidth,
                atlas.height.toFloat() / atlasHeight,
            ) else this.atlasBounds(0f, 0f, 0f, 0f)
            cornerRadius = 0f
            borderWidth = 0f
            this.borderColor.w = 0f
        }
        tag(index, anchor, fill = false)
        return advance
    }

    /**
     * Moves every quad to its anchor's final rect, and clips it to the anchor's clip rect, given as [layout]'s
     * arrays indexed by anchor. Edits the quads in place, the only data copied is each anchor's position.
     */
    fun resolve(layout: Layout) {
        val count = count
        val x = layout.x
        val y = layout.y
        val width = layout.width
        val height = layout.height
        quads.edit { buffer ->
            for (i in 0 until count) {
                val a = anchors[i]
                val quad = buffer[i]
                val rect = quad.rect
                if (fills[i]) {
                    rect(x[a], y[a], width[a], height[a])
                } else {
                    rect.x += x[a]
                    rect.y += y[a]
                }
                quad.clip(layout.clipX0[a], layout.clipY0[a], layout.clipX1[a], layout.clipY1[a])
            }
        }
        sortByTree(layout)
    }

    private var scratch: MemorySegment? = null
    private var rankStarts = IntArray(8)

    /**
     * Reorders quads so each layout tree (the root, then each floating node) is drawn after those below it, see
     * [Layout.rank]. Stable, so quads within a tree keep their order. A counting sort into [scratch] and back,
     * skipped when nothing floats, which is most frames.
     */
    private fun sortByTree(layout: Layout) {
        val count = count
        val rank = layout.rank
        var maxRank = 0
        for (i in 0 until count) maxRank = max(maxRank, rank[anchors[i]])
        if (maxRank == 0) return

        if (rankStarts.size < maxRank + 2) rankStarts = IntArray(maxRank + 2) else rankStarts.fill(0, 0, maxRank + 2)
        for (i in 0 until count) rankStarts[rank[anchors[i]] + 1]++
        for (r in 1..maxRank) rankStarts[r] += rankStarts[r - 1]

        val src = quads.segment
        val dst = scratch?.takeIf { it.byteSize == src.byteSize } ?: memorySegmentOf(src.byteSize.toInt()).also { scratch = it }
        val size = quads.itemSize.toLong()
        for (i in 0 until count) {
            val to = rankStarts[rank[anchors[i]]]++
            src.copy(i * size, dst, to * size, size)
        }
        dst.copy(0, src, 0, count * size)
        quads.dirty = true
    }
}
