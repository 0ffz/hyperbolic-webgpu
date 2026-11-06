package me.dvyy.engine.ui

import kotlin.jvm.JvmInline
import kotlin.math.max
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
 * A tree of layout nodes rebuilt every frame, sized and positioned in a few passes like [Clay](https://github.com/nicbarker/clay):
 *
 * 1. Fit sizes, bottom-up: computed in [close], when all of a node's children have their sizes.
 * 2. Grow/percent sizes, top-down: in [end], once the root (and so every parent) has its size.
 * 3. Positions, top-down: also in [end].
 *
 * Nodes are stored as parallel arrays (struct-of-arrays) indexed by node, reused between frames,
 * so building the tree doesn't allocate once the arrays have grown big enough. Nodes are numbered in the
 * order they're opened, so a parent always comes before its children, and later nodes are drawn on top.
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
    private var widthSizing = IntArray(capacity)
    private var heightSizing = IntArray(capacity)
    private var padX = FloatArray(capacity)
    private var padY = FloatArray(capacity)
    private var gap = FloatArray(capacity)
    private var alignX = FloatArray(capacity)
    private var alignY = FloatArray(capacity)

    /** Node a floating node is positioned relative to, or NONE for nodes in their parent's flow. */
    private var floatAttach = IntArray(capacity)
    private var floatX = FloatArray(capacity)
    private var floatY = FloatArray(capacity)

    // Results, valid after end()
    var x = FloatArray(capacity)
        private set
    var y = FloatArray(capacity)
        private set
    var width = FloatArray(capacity)
        private set
    var height = FloatArray(capacity)
        private set

    private var stack = IntArray(16)
    private var depth = 0

    /** Innermost open node, which new nodes become children of. */
    val current: Int get() = stack[depth - 1]

    /** Most recently closed node, e.g. for attaching drag and drop to the last widget. */
    var lastClosed = NONE
        private set

    /** Starts a new frame, with a root column sized [rootWidth] x [rootHeight] (fitting its content if 0). */
    fun begin(rootWidth: Float, rootHeight: Float, gap: Float) {
        count = 0
        depth = 0
        lastClosed = NONE
        open(
            id = 0,
            width = if (rootWidth > 0f) Sizing.Fixed(rootWidth) else Sizing.Fit,
            height = if (rootHeight > 0f) Sizing.Fixed(rootHeight) else Sizing.Fit,
            horizontal = false, padX = 0f, padY = 0f, gap = gap, alignX = Align.Start, alignY = Align.Start,
        )
        x[ROOT] = 0f
        y[ROOT] = 0f
    }

    fun open(
        id: Int, width: Sizing, height: Sizing, horizontal: Boolean,
        padX: Float, padY: Float, gap: Float, alignX: Align, alignY: Align,
        floatAttach: Int = NONE, floatX: Float = 0f, floatY: Float = 0f,
    ): Int {
        if (count == capacity) growArrays()
        val n = count++
        val parent = if (depth == 0) NONE else current
        this.parent[n] = parent
        firstChild[n] = NONE
        lastChild[n] = NONE
        nextSibling[n] = NONE
        if (parent != NONE) {
            if (lastChild[parent] == NONE) firstChild[parent] = n else nextSibling[lastChild[parent]] = n
            lastChild[parent] = n
        }
        this.id[n] = id
        this.horizontal[n] = horizontal
        widthSizing[n] = width.packed
        heightSizing[n] = height.packed
        this.padX[n] = padX
        this.padY[n] = padY
        this.gap[n] = gap
        this.alignX[n] = alignX.factor
        this.alignY[n] = alignY.factor
        this.floatAttach[n] = floatAttach
        this.floatX[n] = floatX
        this.floatY[n] = floatY
        this.width[n] = 0f
        this.height[n] = 0f

        if (depth == stack.size) stack = stack.copyOf(depth * 2)
        stack[depth++] = n
        return n
    }

    /** Pass 1: sizes the node to fit its children, which are all closed (and so sized) by now. */
    fun close() {
        val n = stack[--depth]
        width[n] = fitSize(n, Sizing(widthSizing[n]), alongX = true)
        height[n] = fitSize(n, Sizing(heightSizing[n]), alongX = false)
        lastClosed = n
    }

    /** Gives node [n] an id after it's been opened, e.g. to make the last widget a drag source. */
    fun setId(n: Int, id: Int) {
        this.id[n] = id
    }

    /** Closes the root and runs the top-down passes, after which [x], [y], [width], [height] are final. */
    fun end() {
        while (depth > 0) close()
        grow(ROOT, alongX = true)
        grow(ROOT, alongX = false)
        place(ROOT)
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

    private fun pad(n: Int, alongX: Boolean) = if (alongX) padX[n] else padY[n]
    private fun sizing(n: Int, alongX: Boolean) = Sizing(if (alongX) widthSizing[n] else heightSizing[n])
    private fun isMainAxis(n: Int, alongX: Boolean) = horizontal[n] == alongX

    /** Space children in the flow take up inside [n] along an axis: summed with gaps along the main axis, the largest across. */
    private fun contentSize(n: Int, alongX: Boolean): Float {
        val main = isMainAxis(n, alongX)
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
        val fit = contentSize(n, alongX) + 2 * pad(n, alongX)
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
     */
    private fun grow(n: Int, alongX: Boolean) {
        val inner = size(n, alongX) - 2 * pad(n, alongX)
        if (isMainAxis(n, alongX)) {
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
        forEachChild(n) { grow(it, alongX) }
    }

    /**
     * Pass 3: positions [n]'s children, then recurses. Floating children go last, so whatever they're
     * attached to (always opened earlier) has its position by then. Positions are rounded so text stays crisp.
     */
    private fun place(n: Int) {
        val horizontal = horizontal[n]
        val innerW = width[n] - 2 * padX[n]
        val innerH = height[n] - 2 * padY[n]
        val leftover = max(0f, (if (horizontal) innerW else innerH) - contentSize(n, horizontal))
        var cursor = leftover * (if (horizontal) alignX[n] else alignY[n])
        forEachChild(n) { c ->
            if (isFloating(c)) return@forEachChild
            if (horizontal) {
                x[c] = round(x[n] + padX[n] + cursor)
                y[c] = round(y[n] + padY[n] + max(0f, innerH - height[c]) * alignY[n])
                cursor += width[c] + gap[n]
            } else {
                x[c] = round(x[n] + padX[n] + max(0f, innerW - width[c]) * alignX[n])
                y[c] = round(y[n] + padY[n] + cursor)
                cursor += height[c] + gap[n]
            }
            place(c)
        }
        forEachChild(n) { c ->
            if (!isFloating(c)) return@forEachChild
            val attach = floatAttach[c]
            x[c] = round(x[attach] + floatX[c])
            y[c] = round(y[attach] + floatY[c])
            place(c)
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
        widthSizing = widthSizing.copyOf(capacity)
        heightSizing = heightSizing.copyOf(capacity)
        padX = padX.copyOf(capacity)
        padY = padY.copyOf(capacity)
        gap = gap.copyOf(capacity)
        alignX = alignX.copyOf(capacity)
        alignY = alignY.copyOf(capacity)
        floatAttach = floatAttach.copyOf(capacity)
        floatX = floatX.copyOf(capacity)
        floatY = floatY.copyOf(capacity)
        x = x.copyOf(capacity)
        y = y.copyOf(capacity)
        width = width.copyOf(capacity)
        height = height.copyOf(capacity)
    }

    companion object {
        const val NONE = -1
        const val ROOT = 0
    }
}
