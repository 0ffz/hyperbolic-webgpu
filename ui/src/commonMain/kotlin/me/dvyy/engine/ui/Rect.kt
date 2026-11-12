package me.dvyy.engine.ui

import kotlin.math.max
import kotlin.math.min

/** Size that takes whatever space is left: [Rect.cut] limits infinity to the space available. */
const val Rest = Float.POSITIVE_INFINITY

/** Height of a [TinyGUI.panel] that's as tall as its contents. */
const val Fit = Float.NaN

/** Side of a rect to [cut][Rect.cut] from. A container's side is its layout direction: Left for rows, Top for columns. */
enum class Side {
    Left, Right, Top, Bottom;

    val horizontal get() = this == Left || this == Right
    val opposite
        get() = when (this) {
            Left -> Right
            Right -> Left
            Top -> Bottom
            Bottom -> Top
        }
}

/** Where something sits in space bigger than it, as a fraction of the leftover space. */
enum class Align(val factor: Float) {
    Start(0f), Center(0.5f), End(1f)
}

/**
 * Screen-space rect from ([x0], [y0]) to ([x1], [y1]), the one thing layout works with: a container is a rect, and
 * everything placed inside it is [cut] off one of its sides, like [RectCut](https://halt.software/p/rectcut-for-dead-simple-ui-layouts).
 *
 * Mutable, since cutting shrinks the rect being cut from.
 */
data class Rect(var x0: Float, var y0: Float, var x1: Float, var y1: Float) {
    val width get() = x1 - x0
    val height get() = y1 - y0

    fun contains(x: Float, y: Float) = x >= x0 && x < x1 && y >= y0 && y < y1

    /**
     * Slices [amount] off [side], shrinking this rect, and returns the slice. [Rest] takes whatever is left.
     *
     * Any other amount is cut in full, even past the far side when it doesn't fit: the slice then overflows
     * this rect (which is left inside out), for a clip to cut off. That keeps things their size rather than
     * squashing them into whatever space is left.
     */
    fun cut(side: Side, amount: Float): Rect = when (side) {
        Side.Left -> {
            val edge = if (amount == Rest) x1 else x0 + amount
            Rect(x0, y0, edge, y1).also { x0 = edge }
        }

        Side.Right -> {
            val edge = if (amount == Rest) x0 else x1 - amount
            Rect(edge, y0, x1, y1).also { x1 = edge }
        }

        Side.Top -> {
            val edge = if (amount == Rest) y1 else y0 + amount
            Rect(x0, y0, x1, edge).also { y0 = edge }
        }

        Side.Bottom -> {
            val edge = if (amount == Rest) y0 else y1 - amount
            Rect(x0, edge, x1, y1).also { y1 = edge }
        }
    }

    /** Copy shrunk by [x] on the left and right, and [y] on the top and bottom. */
    fun inset(x: Float, y: Float = x) = Rect(x0 + x, y0 + y, x1 - x, y1 - y)

    fun intersect(other: Rect) = Rect(max(x0, other.x0), max(y0, other.y0), min(x1, other.x1), min(y1, other.y1))
}
