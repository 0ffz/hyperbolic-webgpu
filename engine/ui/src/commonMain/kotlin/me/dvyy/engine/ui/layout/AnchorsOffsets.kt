package me.dvyy.engine.ui.layout

import kotlin.jvm.JvmInline
import kotlin.math.roundToInt

// Mostly llm-generated code to help pack without needing an object alloc
// Anchors only support 0f..1f ranges,
// offsets can go larger, with some subpixel accuracy with 1/16px range up to around 2048 ranges
private const val A_SCALE = 65535f
private const val A_INV = 1f / 65535f

private fun quantA(v: Float): Long = (v.coerceIn(0f, 1f) * A_SCALE + 0.5f).toLong()

/**
 * Four packed floats in [0..1]x[0..1] range.
 */
@JvmInline
value class Anchors internal constructor(val bits: Long) {
    val left: Float get() = ((bits ushr 48) and 0xFFFF).toFloat() * A_INV
    val top: Float get() = ((bits ushr 32) and 0xFFFF).toFloat() * A_INV
    val right: Float get() = ((bits ushr 16) and 0xFFFF).toFloat() * A_INV
    val bottom: Float get() = (bits and 0xFFFF).toFloat() * A_INV

    companion object {
        fun at(x: Float, y: Float) = Anchors(x, y, x, y)        // a point anchor
        val Bounds = Anchors(0f, 0f, 1f, 1f)
        val Center = at(0.5f, 0.5f)
        val TopEdge = Anchors(0f, 0f, 1f, 0f)
        val TopLeft = Anchors(0f, 0f, 0f, 0f)
        val BottomEdge = Anchors(0f, 1f, 1f, 1f)
        val LeftEdge = Anchors(0f, 0f, 0f, 1f)
        val RightEdge = Anchors(1f, 0f, 1f, 1f)
    }
}

fun Anchors(l: Float, t: Float, r: Float, b: Float) = Anchors(
    (quantA(l) shl 48) or (quantA(t) shl 32) or (quantA(r) shl 16) or quantA(b)
)

private fun quantO(v: Float): Long =
    ((v * 16f).roundToInt().coerceIn(-32768, 32767).toLong() and 0xFFFF)

private fun lane(bits: Long, shift: Int): Float = (bits shr shift).toShort() / 16f

/**
 * Four packed floats specifying absolute px offsets, used for avoiding an object allocation when calling draw command functions.
 * Limited to ~2048px of range, if you need more, explicitly set the floats on a [me.dvyy.engine.ui.drawing.DrawCommand] object
 * or anchor to a parent positioned closer to the target draw command.
 */
@JvmInline
value class Offsets internal constructor(val bits: Long) {
    val left: Float get() = lane(bits, 48)
    val top: Float get() = lane(bits, 32)
    val right: Float get() = lane(bits, 16)
    val bottom: Float get() = lane(bits, 0)

    companion object {
        val None = Offsets(0L)
    }
}

fun Offsets(l: Float, t: Float, r: Float, b: Float) = Offsets(
    (quantO(l) shl 48) or (quantO(t) shl 32) or (quantO(r) shl 16) or quantO(b)
)