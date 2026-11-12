package me.dvyy.engine.ui

import io.ygdrasil.webgpu.Color
import me.dvyy.engine.buffers.StorageBuffer
import me.dvyy.engine.ui.text.Font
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
 * Knows nothing about layout or widgets: positions are in screen pixels.
 *
 * Every quad is clipped to [clip] and tagged with [layer] at the time it's drawn. [finish] then moves higher
 * layers after lower ones (keeping the order within a layer), so e.g. a popup can be drawn in the middle of
 * the panel that opens it and still end up on top.
 *
 * Positions take separate floats rather than vectors so drawing doesn't allocate.
 */
class Canvas(@PublishedApi internal val quads: StorageBuffer<UiQuad>) {
    /** Number of quads drawn this frame. */
    val count: Int get() = quads.size

    /** Draw order of quads drawn from now on, higher is on top. */
    var layer = 0

    /** Quads drawn from now on are cut off outside this rect. Replaced (not mutated) to change it. */
    var clip = NO_CLIP

    private var layers = IntArray(256)

    fun begin() {
        quads.clear()
        layer = 0
        clip = NO_CLIP
    }

    private fun isVisible(color: Color, borderColor: Color, borderWidth: Float) =
        color.a != 0.0 || (borderWidth != 0f && borderColor.a != 0.0)

    /** Rounded rect at ([x], [y]). Returns its index, or -1 if it's invisible and so skipped. */
    fun rect(
        x: Float, y: Float, width: Float, height: Float, color: Color,
        radius: Float = 4f, borderColor: Color = color, borderWidth: Float = 0f,
    ): Int {
        if (!isVisible(color, borderColor, borderWidth)) return -1
        val index = count
        val c = clip
        quads.append {
            this.rect(x, y, width, height)
            this.color(color)
            this.borderColor(borderColor)
            this.atlasBounds(0f, 0f, 0f, 0f)
            this.cornerRadius = radius
            this.borderWidth = borderWidth
            this.clip(c.x0, c.y0, c.x1, c.y1)
        }
        tag(index)
        return index
    }

    fun rect(r: Rect, color: Color, radius: Float = 4f, borderColor: Color = color, borderWidth: Float = 0f) =
        rect(r.x0, r.y0, r.width, r.height, color, radius, borderColor, borderWidth)

    /** Moves quad [index] (from [rect]) to [r], e.g. a background drawn before its contents decided its size. */
    fun setRect(index: Int, r: Rect) {
        if (index < 0) return
        quads.edit(index) { rect(r.x0, r.y0, r.width, r.height) }
    }

    /** The UI shader rounds corners with an SDF, so a circle is a square rect with radius = half its size. */
    fun circle(centerX: Float, centerY: Float, radius: Float, color: Color, borderColor: Color = color, borderWidth: Float = 0f) =
        rect(centerX - radius, centerY - radius, 2 * radius, 2 * radius, color, radius, borderColor, borderWidth)

    /** Records the current layer for the quad just appended at [index]. */
    private fun tag(index: Int) {
        if (index >= layers.size) layers = layers.copyOf(layers.size * 2)
        layers[index] = layer
    }

    fun textWidth(text: String, font: Font, size: Float) = textWidth(text, 0, text.length, font, size)

    /** Width of the characters of [text] from [start] until [end], without making a substring. */
    fun textWidth(text: String, start: Int, end: Int, font: Font, size: Float): Float {
        var width = 0.0
        for (i in start until end) width += font.glyph(text[i])?.advance ?: 0.0
        return width.toFloat() * size
    }

    fun lineHeight(font: Font, size: Float) = font.metrics.lineHeight.toFloat() * size

    /** Draws [text] with its top-left at ([x], [y]), one quad per visible glyph. */
    fun text(x: Float, y: Float, text: String, font: Font, size: Float, color: Color) =
        text(x, y, text, 0, text.length, font, size, color)

    /** Draws the characters of [text] from [start] until [end], e.g. one line of wrapped text. */
    fun text(x: Float, y: Float, text: String, start: Int, end: Int, font: Font, size: Float, color: Color) {
        var penX = x
        val baseline = round(y + font.metrics.ascender.toFloat() * size)
        for (i in start until end) penX += glyph(penX, baseline, text[i], font, size, color)
    }

    /**
     * Draws one glyph with its origin at ([x], [baseline]), and returns how far the pen
     * moves after it. Whitespace only moves the pen. Everything that draws text comes down to this.
     */
    fun glyph(x: Float, baseline: Float, char: Char, font: Font, size: Float, color: Color): Float {
        val glyph = font.glyph(char) ?: return 0f
        val advance = glyph.advance.toFloat() * size
        val bounds = glyph.planeBounds ?: return advance
        val atlasWidth = font.atlas.width.toFloat()
        val atlasHeight = font.atlas.height.toFloat()
        val index = count
        val c = clip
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
            this.clip(c.x0, c.y0, c.x1, c.y1)
        }
        tag(index)
        return advance
    }

    private var scratch: MemorySegment? = null
    private var layerStarts = IntArray(8)

    /**
     * Reorders quads so each layer is drawn after those below it. Stable, so quads within a layer keep their order.
     * A counting sort into [scratch] and back, skipped when everything is on layer 0, which is most frames.
     */
    fun finish() {
        val count = count
        var maxLayer = 0
        for (i in 0 until count) maxLayer = max(maxLayer, layers[i])
        if (maxLayer == 0) return

        if (layerStarts.size < maxLayer + 2) layerStarts = IntArray(maxLayer + 2) else layerStarts.fill(0, 0, maxLayer + 2)
        for (i in 0 until count) layerStarts[layers[i] + 1]++
        for (l in 1..maxLayer) layerStarts[l] += layerStarts[l - 1]

        val src = quads.segment
        val dst = scratch?.takeIf { it.byteSize == src.byteSize } ?: memorySegmentOf(src.byteSize.toInt()).also { scratch = it }
        val size = quads.itemSize.toLong()
        for (i in 0 until count) {
            val to = layerStarts[layers[i]]++
            src.copy(i * size, dst, to * size, size)
        }
        dst.copy(0, src, 0, count * size)
        quads.dirty = true
    }

    companion object {
        /** Clip of quads that aren't clipped. Big, but not infinite so the GPU doesn't have to deal with inf. Don't mutate. */
        val NO_CLIP = Rect(-1e6f, -1e6f, 1e6f, 1e6f)
    }
}
