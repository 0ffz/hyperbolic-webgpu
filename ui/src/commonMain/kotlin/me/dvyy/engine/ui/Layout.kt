/*
This file is a derivative work of Clay (https://github.com/nicbarker/clay) and inherits its license:

zlib/libpng license

Copyright (c) 2024 Nic Barker

This software is provided 'as-is', without any express or implied warranty.
In no event will the authors be held liable for any damages arising from the
use of this software.

Permission is granted to anyone to use this software for any purpose,
including commercial applications, and to alter it and redistribute it
freely, subject to the following restrictions:

    1. The origin of this software must not be misrepresented; you must not
    claim that you wrote the original software. If you use this software in a
    product, an acknowledgment in the product documentation would be
    appreciated but is not required.

    2. Altered source versions must be plainly marked as such, and must not
    be misrepresented as being the original software.

    3. This notice may not be removed or altered from any source
    distribution.
 */
package me.dvyy.engine.ui

import androidx.collection.MutableIntIntMap
import kotlin.jvm.JvmInline
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

enum class Direction {
    VERTICAL, HORIZONTAL
}

/** Where children sit in the space left over inside a node, as a fraction of it. */
enum class Align(val factor: Float) {
    Start(0f), Center(0.5f), End(1f)
}

/**
 * How a node is sized along one axis, like Clay's `Clay_SizingAxis`:
 * - [Fit]: wraps its children (plus padding), optionally at least some minimum.
 * - [Fixed]: exactly some size.
 * - [Grow]: takes an equal share of the space left over in its parent (or the whole cross axis).
 * - [Percent]: a fraction of the parent's inner size.
 *
 * Packed into an Int so passing one around never allocates, on JS too (where a Long would be an object).
 * The top bits hold the kind, the rest a fixed-point value with 1/256 px precision, which is plenty for UI.
 */
@JvmInline
value class Sizing @PublishedApi internal constructor(@PublishedApi internal val packed: Int) {
    val kind: Int get() = packed ushr KIND_SHIFT
    val value: Float get() = (packed and VALUE_MASK) / SCALE

    override fun toString() = when (kind) {
        FIT -> "Fit(min = $value)"
        FIXED -> "Fixed($value)"
        GROW -> "Grow"
        else -> "Percent($value)"
    }

    companion object {
        const val FIT = 0
        const val FIXED = 1
        const val GROW = 2
        const val PERCENT = 3

        private const val KIND_SHIFT = 29
        private const val VALUE_MASK = (1 shl KIND_SHIFT) - 1
        private const val SCALE = 256f

        private fun of(kind: Int, value: Float): Sizing {
            require(value >= 0f) { "Sizes can't be negative, got $value" }
            return Sizing((kind shl KIND_SHIFT) or (value * SCALE).toInt().coerceAtMost(VALUE_MASK))
        }

        val Fit = Sizing(FIT shl KIND_SHIFT)
        val Grow = Sizing(GROW shl KIND_SHIFT)
        fun Fit(min: Float) = of(FIT, min)
        fun Fixed(px: Float) = of(FIXED, px)
        fun Fixed(px: Double) = of(FIXED, px.toFloat())
        fun Percent(fraction: Float) = of(PERCENT, fraction)
    }
}

/**
 * Space between a node's edges and its children on each side, like Clay's `Clay_Padding` (`{ left, right, top, bottom }`).
 * Packed into an Int like [Sizing], so each side is a whole number of pixels from 0 to 255 (Clay's are uint16).
 */
@JvmInline
value class Padding @PublishedApi internal constructor(@PublishedApi internal val packed: Int) {
    val left: Float get() = (packed and 0xff).toFloat()
    val right: Float get() = (packed ushr 8 and 0xff).toFloat()
    val top: Float get() = (packed ushr 16 and 0xff).toFloat()
    val bottom: Float get() = (packed ushr 24 and 0xff).toFloat()

    override fun toString() = "Padding(left = $left, right = $right, top = $top, bottom = $bottom)"

    companion object {
        val None = Padding(0)

        /** Same padding on every side, like `CLAY_PADDING_ALL`. */
        fun all(padding: Float) = Padding(padding, padding, padding, padding)

        /** [x] on the left and right, [y] on the top and bottom. */
        fun xy(x: Float, y: Float) = Padding(x, x, y, y)

        @PublishedApi
        internal fun side(value: Float): Int {
            val px = round(value).toInt()
            require(px in 0..255) { "Padding must be between 0 and 255 px, got $value" }
            return px
        }
    }
}

fun Padding(left: Float = 0f, right: Float = 0f, top: Float = 0f, bottom: Float = 0f) = Padding(
    Padding.side(left) or (Padding.side(right) shl 8) or (Padding.side(top) shl 16) or (Padding.side(bottom) shl 24),
)

/**
 * A tree of layout nodes rebuilt every frame, sized and positioned in a few passes like [Clay](https://github.com/nicbarker/clay):
 *
 * 1. Fit widths, bottom-up: computed in [close], when all of a node's children have their widths.
 * 2. Grow/percent widths, top-down: in [end], once the root (and so every parent) has its width.
 * 3. Fit heights, bottom-up: now that widths are final, wrapping rows know where their lines break.
 *    Clay wraps text at this point for the same reason.
 * 4. Grow/percent heights, top-down.
 * 5. Positions, top-down.
 *
 * Nodes are stored as parallel arrays (struct-of-arrays) indexed by node, reused between frames,
 * so building the tree doesn't allocate once the arrays have grown big enough. Nodes are numbered in the
 * order they're opened, so a parent always comes before its children.
 *
 * Like Clay, the root and every floating node start their own tree: each tree is drawn on top of the trees before
 * it, ordered by [zIndex][open] and then by when it was opened. Within a tree, later nodes are drawn on top. [rank] gives
 * each node its tree's place in that order.
 */
class Layout {
    /** Number of nodes this frame. */
    var count = 0
        private set

    private var capacity = 64

    // Tree, as node indices (NONE when missing)
    private var parent = IntArray(capacity)
    private var firstChild = IntArray(capacity)
    private var lastChild = IntArray(capacity)
    private var nextSibling = IntArray(capacity)

    // Config
    /** Id used for hit-testing, or 0 for plain layout nodes. */
    var id = IntArray(capacity)
        private set
    private var horizontal = BooleanArray(capacity)

    /** Horizontal nodes that start a new line when the next child doesn't fit, like CSS `flex-wrap`. */
    private var wrap = BooleanArray(capacity)
    private var widthSizing = IntArray(capacity)
    private var heightSizing = IntArray(capacity)
    private var padding = IntArray(capacity)
    private var gap = FloatArray(capacity)
    private var alignX = FloatArray(capacity)
    private var alignY = FloatArray(capacity)

    /** Node a floating node is positioned relative to, or NONE for nodes in their parent's flow. */
    private var floatAttach = IntArray(capacity)
    private var floatX = FloatArray(capacity)
    private var floatY = FloatArray(capacity)

    /**
     * Point on both the floating node and what it's attached to that line up (before the offset), as a fraction of
     * their sizes. (0, 0) puts top-left corners together, (1, 1) bottom-right ones. Clay lets the two differ.
     */
    private var floatAlignX = FloatArray(capacity)
    private var floatAlignY = FloatArray(capacity)

    /** Draw order of a floating node's tree among the others, like Clay's `zIndex`. */
    private var zIndex = IntArray(capacity)

    /** Root of the tree each node is in: ROOT, or the floating node it's (inside of). */
    private var root = IntArray(capacity)

    /** Place of each node's tree in draw order, valid after [end]. Higher is drawn on top. */
    var rank = IntArray(capacity)
        private set
    private var roots = IntArray(8)

    /**
     * Id that ids declared inside each node are scoped by: its own, or else its parent's scope. Like the seed of
     * Clay's `CLAY_ID_LOCAL`, except Clay seeds from the open element even if it has no id (and so only a generated one).
     */
    private var scope = IntArray(capacity)

    /** Id -> node, like Clay's element hash map. */
    private val byId = MutableIntIntMap()

    /**
     * Nodes that hide whatever of their children falls outside them, like Clay's `clip`. Their children don't
     * count towards their fit size either, since the point is to let them overflow.
     */
    private var clip = BooleanArray(capacity)

    /** How far a node's children are scrolled, like Clay's `childOffset`. */
    private var scrollX = FloatArray(capacity)
    private var scrollY = FloatArray(capacity)

    // Results, valid after end()
    var x = FloatArray(capacity)
        private set
    var y = FloatArray(capacity)
        private set
    var width = FloatArray(capacity)
        private set
    var height = FloatArray(capacity)
        private set

    /** Visible part of each node as (x0, y0, x1, y1): the intersection of the clipping nodes it's in. */
    var clipX0 = FloatArray(capacity)
        private set
    var clipY0 = FloatArray(capacity)
        private set
    var clipX1 = FloatArray(capacity)
        private set
    var clipY1 = FloatArray(capacity)
        private set

    private var stack = IntArray(16)
    private var depth = 0

    /** Innermost open node, which new nodes become children of. */
    val current: Int get() = stack[depth - 1]

    /** Most recently closed node, e.g. for attaching drag and drop to the last widget. */
    var lastClosed = NONE
        private set

    /** Id that ids declared now should be scoped by, see [scope]. */
    val currentScope: Int get() = scope[current]

    /** Node with [id] this frame, or NONE. */
    fun find(id: Int): Int = byId.getOrDefault(id, NONE)

    /** Whether ([px], [py]) is on the visible (unclipped) part of node [n]. */
    fun contains(n: Int, px: Float, py: Float): Boolean =
        px >= max(x[n], clipX0[n]) && px <= min(x[n] + width[n], clipX1[n]) &&
            py >= max(y[n], clipY0[n]) && py <= min(y[n] + height[n], clipY1[n])

    /** Starts a new frame, with a root column sized [rootWidth] x [rootHeight] (fitting its content if 0). */
    fun begin(rootWidth: Float, rootHeight: Float, gap: Float) {
        count = 0
        depth = 0
        lastClosed = NONE
        byId.clear()
        open(
            id = 0,
            width = if (rootWidth > 0f) Sizing.Fixed(rootWidth) else Sizing.Fit,
            height = if (rootHeight > 0f) Sizing.Fixed(rootHeight) else Sizing.Fit,
            horizontal = false, padding = Padding.None, gap = gap, alignX = Align.Start, alignY = Align.Start,
        )
        x[ROOT] = 0f
        y[ROOT] = 0f
    }

    /**
     * Opens a node as a child of the current one. A [floatAttach] other than NONE makes it floating: positioned
     * relative to that node (or its parent for [PARENT]) instead of in the flow, and drawn on top as its own tree.
     */
    fun open(
        id: Int, width: Sizing, height: Sizing, horizontal: Boolean,
        padding: Padding, gap: Float, alignX: Align, alignY: Align,
        floatAttach: Int = NONE, floatX: Float = 0f, floatY: Float = 0f,
        wrap: Boolean = false, floatAlignX: Float = 0f, floatAlignY: Float = 0f,
        clip: Boolean = false, scrollX: Float = 0f, scrollY: Float = 0f,
        zIndex: Int = 0,
    ): Int {
        if (count == capacity) growArrays()
        val n = count++
        val parent = if (depth == 0) NONE else current
        val floatAttach = if (floatAttach == PARENT) parent else floatAttach
        this.parent[n] = parent
        root[n] = if (parent == NONE || floatAttach != NONE) n else root[parent]
        scope[n] = if (id != 0 || parent == NONE) id else scope[parent]
        if (id != 0) byId[id] = n
        this.zIndex[n] = zIndex
        firstChild[n] = NONE
        lastChild[n] = NONE
        nextSibling[n] = NONE
        if (parent != NONE) {
            if (lastChild[parent] == NONE) firstChild[parent] = n else nextSibling[lastChild[parent]] = n
            lastChild[parent] = n
        }
        this.id[n] = id
        this.horizontal[n] = horizontal
        this.wrap[n] = wrap && horizontal
        widthSizing[n] = width.packed
        heightSizing[n] = height.packed
        this.padding[n] = padding.packed
        this.gap[n] = gap
        this.alignX[n] = alignX.factor
        this.alignY[n] = alignY.factor
        this.floatAttach[n] = floatAttach
        this.floatX[n] = floatX
        this.floatY[n] = floatY
        this.floatAlignX[n] = floatAlignX
        this.floatAlignY[n] = floatAlignY
        this.clip[n] = clip
        this.scrollX[n] = scrollX
        this.scrollY[n] = scrollY
        this.width[n] = 0f
        this.height[n] = 0f

        if (depth == stack.size) stack = stack.copyOf(depth * 2)
        stack[depth++] = n
        return n
    }

    /** Pass 1: fits the node's width to its children, which are all closed (and so have widths) by now. */
    fun close() {
        val n = stack[--depth]
        width[n] = fitSize(n, Sizing(widthSizing[n]), alongX = true)
        lastClosed = n
    }

    /** Gives node [n] an id after it's been opened, e.g. to make the last widget a drag source. */
    fun setId(n: Int, id: Int) {
        this.id[n] = id
        if (id != 0) byId[id] = n
    }

    /** Closes the root and runs the top-down passes, after which [x], [y], [width], [height] are final. */
    fun end() {
        while (depth > 0) close()
        grow(ROOT, alongX = true)
        // Pass 3: children always come after their parent, so going backwards is bottom-up
        for (n in count - 1 downTo 0) height[n] = fitSize(n, Sizing(heightSizing[n]), alongX = false)
        grow(ROOT, alongX = false)
        setClip(ROOT, NONE)
        place(ROOT)
        rankTrees()
    }

    /** Orders the trees by z-index, then by when they were opened (like Clay's stable sort of its tree roots). */
    private fun rankTrees() {
        var rootCount = 0
        for (n in 0 until count) if (root[n] == n) {
            if (rootCount == roots.size) roots = roots.copyOf(rootCount * 2)
            roots[rootCount++] = n
        }
        // Insertion sort, since there are only ever a few trees and it's stable
        for (i in 1 until rootCount) {
            val r = roots[i]
            var j = i - 1
            while (j >= 0 && zIndex[roots[j]] > zIndex[r]) {
                roots[j + 1] = roots[j]
                j--
            }
            roots[j + 1] = r
        }
        for (i in 0 until rootCount) rank[roots[i]] = i
        for (n in 0 until count) rank[n] = rank[root[n]]
    }

    private inline fun forEachChild(n: Int, block: (Int) -> Unit) {
        var c = firstChild[n]
        while (c != NONE) {
            block(c)
            c = nextSibling[c]
        }
    }

    private fun isFloating(n: Int) = floatAttach[n] != NONE
    private fun size(n: Int, alongX: Boolean) = if (alongX) width[n] else height[n]
    private fun setSize(n: Int, alongX: Boolean, value: Float) {
        if (alongX) width[n] = value else height[n] = value
    }

    /** Padding before (left/top) and in total along an axis. */
    private fun padStart(n: Int, alongX: Boolean) = Padding(padding[n]).let { if (alongX) it.left else it.top }
    private fun padTotal(n: Int, alongX: Boolean) =
        Padding(padding[n]).let { if (alongX) it.left + it.right else it.top + it.bottom }
    private fun sizing(n: Int, alongX: Boolean) = Sizing(if (alongX) widthSizing[n] else heightSizing[n])
    private fun isMainAxis(n: Int, alongX: Boolean) = horizontal[n] == alongX

    // Set by nextLine, fields rather than a returned object so it doesn't allocate
    private var lineWidth = 0f
    private var lineHeight = 0f

    /**
     * Finds the line of wrapping node [n] that starts at child [first]: as many children as fit in [n]'s width,
     * and always at least one. Sets [lineWidth]/[lineHeight] and returns the child starting the next line (or NONE).
     */
    private fun nextLine(n: Int, first: Int): Int {
        val inner = width[n] - padTotal(n, alongX = true)
        lineWidth = 0f
        lineHeight = 0f
        var children = 0
        var c = first
        while (c != NONE) {
            if (!isFloating(c)) {
                val widthWith = if (children == 0) width[c] else lineWidth + gap[n] + width[c]
                if (children > 0 && widthWith > inner) break
                lineWidth = widthWith
                lineHeight = max(lineHeight, height[c])
                children++
            }
            c = nextSibling[c]
        }
        return c
    }

    /**
     * Space children in the flow take up inside [n] along an axis: summed with gaps along the main axis, the largest across.
     * A wrapping node only needs to be as wide as its widest child, and is as tall as its lines stacked up.
     */
    private fun contentSize(n: Int, alongX: Boolean): Float {
        if (wrap[n] && !alongX) {
            var total = 0f
            var lines = 0
            var c = firstChild[n]
            while (c != NONE) {
                c = nextLine(n, c)
                total += lineHeight
                lines++
            }
            return total + gap[n] * max(0, lines - 1)
        }
        val main = isMainAxis(n, alongX) && !wrap[n]
        var total = 0f
        var children = 0
        forEachChild(n) { c ->
            if (isFloating(c)) return@forEachChild
            val s = size(c, alongX)
            total = if (main) total + s else max(total, s)
            children++
        }
        if (main && children > 1) total += gap[n] * (children - 1)
        return total
    }

    private fun fitSize(n: Int, sizing: Sizing, alongX: Boolean): Float {
        val fit = (if (clip[n]) 0f else contentSize(n, alongX)) + padTotal(n, alongX)
        return when (sizing.kind) {
            Sizing.FIXED -> sizing.value
            Sizing.FIT -> max(fit, sizing.value)
            // Percentages are filled in once the parent's size is known, until then they act like Fit
            else -> fit
        }
    }

    /**
     * Pass 2: hands out [n]'s leftover space to its Grow/Percent children, then recurses so they can do the same.
     * Clay grows the smallest children first so siblings even out, splitting equally is simpler and fine for us.
     * Floating children Grow to (or take a percentage of) whatever they're attached to, like in Clay.
     */
    private fun grow(n: Int, alongX: Boolean) {
        val inner = size(n, alongX) - padTotal(n, alongX)
        if (wrap[n]) {
            // Lines aren't known until widths are, so only percentages (of the whole width) make sense here
            if (alongX) forEachChild(n) { c ->
                val sizing = sizing(c, alongX = true)
                if (!isFloating(c) && sizing.kind == Sizing.PERCENT) width[c] = inner * sizing.value
            }
        } else if (isMainAxis(n, alongX)) {
            var used = contentSize(n, alongX)
            var growers = 0
            forEachChild(n) { c ->
                if (isFloating(c)) return@forEachChild
                val sizing = sizing(c, alongX)
                when (sizing.kind) {
                    Sizing.PERCENT -> {
                        val s = inner * sizing.value
                        used += s - size(c, alongX)
                        setSize(c, alongX, s)
                    }

                    Sizing.GROW -> growers++
                }
            }
            val remaining = inner - used
            if (growers > 0 && remaining > 0f) forEachChild(n) { c ->
                if (!isFloating(c) && sizing(c, alongX).kind == Sizing.GROW)
                    setSize(c, alongX, size(c, alongX) + remaining / growers)
            }
        } else forEachChild(n) { c ->
            if (isFloating(c)) return@forEachChild
            val sizing = sizing(c, alongX)
            when (sizing.kind) {
                Sizing.GROW -> setSize(c, alongX, max(size(c, alongX), inner))
                Sizing.PERCENT -> setSize(c, alongX, inner * sizing.value)
            }
        }
        // Whatever they're attached to was opened earlier, so its size along this axis is already final
        forEachChild(n) { c ->
            if (!isFloating(c)) return@forEachChild
            val sizing = sizing(c, alongX)
            val attached = size(floatAttach[c], alongX)
            when (sizing.kind) {
                Sizing.GROW -> setSize(c, alongX, attached)
                Sizing.PERCENT -> setSize(c, alongX, attached * sizing.value)
            }
        }
        forEachChild(n) { grow(it, alongX) }
    }

    /**
     * Pass 3: positions [n]'s children, then recurses. Floating children go last, so whatever they're
     * attached to (always opened earlier) has its position by then. Positions are rounded so text stays crisp.
     */
    private fun place(n: Int) {
        val horizontal = horizontal[n]
        val innerW = width[n] - padTotal(n, alongX = true)
        val innerH = height[n] - padTotal(n, alongX = false)
        if (wrap[n]) placeLines(n, innerW, innerH) else placeInFlow(n, horizontal, innerW, innerH)
        forEachChild(n) { c ->
            if (!isFloating(c)) return@forEachChild
            val attach = floatAttach[c]
            x[c] = round(x[attach] + (width[attach] - width[c]) * floatAlignX[c] + floatX[c])
            y[c] = round(y[attach] + (height[attach] - height[c]) * floatAlignY[c] + floatY[c])
            // Floating nodes escape their parent's clipping, so e.g. a popup isn't cut off by the panel it's in
            setClip(c, NONE)
            place(c)
        }
    }

    /** Sets [n]'s clip rect from its [parent]'s (or none), once [n] has its position. */
    private fun setClip(n: Int, parent: Int) {
        if (parent == NONE) {
            clipX0[n] = -NO_CLIP; clipY0[n] = -NO_CLIP; clipX1[n] = NO_CLIP; clipY1[n] = NO_CLIP
        } else {
            clipX0[n] = clipX0[parent]; clipY0[n] = clipY0[parent]; clipX1[n] = clipX1[parent]; clipY1[n] = clipY1[parent]
        }
        if (clip[n]) {
            clipX0[n] = max(clipX0[n], x[n])
            clipY0[n] = max(clipY0[n], y[n])
            clipX1[n] = min(clipX1[n], x[n] + width[n])
            clipY1[n] = min(clipY1[n], y[n] + height[n])
        }
    }

    private fun placeInFlow(n: Int, horizontal: Boolean, innerW: Float, innerH: Float) {
        val leftover = max(0f, (if (horizontal) innerW else innerH) - contentSize(n, horizontal))
        var cursor = leftover * (if (horizontal) alignX[n] else alignY[n])
        forEachChild(n) { c ->
            if (isFloating(c)) return@forEachChild
            val originX = x[n] + padStart(n, alongX = true) - scrollX[n]
            val originY = y[n] + padStart(n, alongX = false) - scrollY[n]
            if (horizontal) {
                x[c] = round(originX + cursor)
                y[c] = round(originY + max(0f, innerH - height[c]) * alignY[n])
                cursor += width[c] + gap[n]
            } else {
                x[c] = round(originX + max(0f, innerW - width[c]) * alignX[n])
                y[c] = round(originY + cursor)
                cursor += height[c] + gap[n]
            }
            setClip(c, n)
            place(c)
        }
    }

    /** Like [placeInFlow] for a wrapping node: each line is aligned on its own, and children within their line's height. */
    private fun placeLines(n: Int, innerW: Float, innerH: Float) {
        var lineY = max(0f, innerH - contentSize(n, alongX = false)) * alignY[n]
        var lineStart = firstChild[n]
        while (lineStart != NONE) {
            val lineEnd = nextLine(n, lineStart)
            // Copied since placing children (recursively) can call nextLine again
            val lineHeight = lineHeight
            var cursor = max(0f, innerW - lineWidth) * alignX[n]
            var c = lineStart
            while (c != lineEnd) {
                if (!isFloating(c)) {
                    x[c] = round(x[n] + padStart(n, alongX = true) - scrollX[n] + cursor)
                    y[c] = round(y[n] + padStart(n, alongX = false) - scrollY[n] + lineY + (lineHeight - height[c]) * alignY[n])
                    cursor += width[c] + gap[n]
                    setClip(c, n)
                    place(c)
                }
                c = nextSibling[c]
            }
            lineY += lineHeight + gap[n]
            lineStart = lineEnd
        }
    }

    private fun growArrays() {
        capacity *= 2
        parent = parent.copyOf(capacity)
        firstChild = firstChild.copyOf(capacity)
        lastChild = lastChild.copyOf(capacity)
        nextSibling = nextSibling.copyOf(capacity)
        id = id.copyOf(capacity)
        horizontal = horizontal.copyOf(capacity)
        wrap = wrap.copyOf(capacity)
        widthSizing = widthSizing.copyOf(capacity)
        heightSizing = heightSizing.copyOf(capacity)
        padding = padding.copyOf(capacity)
        zIndex = zIndex.copyOf(capacity)
        root = root.copyOf(capacity)
        rank = rank.copyOf(capacity)
        scope = scope.copyOf(capacity)
        gap = gap.copyOf(capacity)
        alignX = alignX.copyOf(capacity)
        alignY = alignY.copyOf(capacity)
        floatAttach = floatAttach.copyOf(capacity)
        floatX = floatX.copyOf(capacity)
        floatY = floatY.copyOf(capacity)
        floatAlignX = floatAlignX.copyOf(capacity)
        floatAlignY = floatAlignY.copyOf(capacity)
        clip = clip.copyOf(capacity)
        scrollX = scrollX.copyOf(capacity)
        scrollY = scrollY.copyOf(capacity)
        clipX0 = clipX0.copyOf(capacity)
        clipY0 = clipY0.copyOf(capacity)
        clipX1 = clipX1.copyOf(capacity)
        clipY1 = clipY1.copyOf(capacity)
        x = x.copyOf(capacity)
        y = y.copyOf(capacity)
        width = width.copyOf(capacity)
        height = height.copyOf(capacity)
    }

    companion object {
        const val NONE = -1
        const val ROOT = 0

        /** Attaches a floating node to its parent, like Clay's `CLAY_ATTACH_TO_PARENT`. */
        const val PARENT = -2

        /** Clip rect bounds of nodes that aren't clipped. Big, but not infinite so the GPU doesn't have to deal with inf. */
        const val NO_CLIP = 1e6f
    }
}
