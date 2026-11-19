package me.dvyy.engine.ui.layout

import androidx.compose.ui.unit.Constraints
import kotlin.jvm.JvmInline
import kotlin.math.roundToInt

/** Masks off a float's sign bit. Lengths are never negative, so we use each half's sign bit as a flag. */
private const val ABS = 0x7FFF_FFFF
private const val FILL_BIT = Long.MIN_VALUE // sign bit of the high (min) float

interface DensityContext {
    val density: Float
}

/** Converts to whole pixels. An infinite value maps to [Int.MAX_VALUE] since [Float.roundToInt] clamps. */
context(context: DensityContext)
fun Dp.toPx() = (context.density * value).roundToInt()

/**
 * Constrains [width] and [height] to these measured [Constraints].
 * These can only ever decrease max bounds or increase lower bounds.
 */
@PublishedApi
context(density: DensityContext)
internal fun Constraints.constrain(width: Length, height: Length): Constraints {
    fun constrainAxis(length: Length, inMin: Int, inMax: Int): AxisConstraints {
        // roundToInt clamps +∞ to Int.MAX_VALUE, which Constraints treats as unbounded
        val lo = (length.min * density.density).roundToInt()
        val hi = (length.max * density.density).roundToInt()

        if (length.isFill && inMax != Int.MAX_VALUE) {
            val v = inMax.coerceIn(lo, hi).coerceIn(inMin, inMax)
            return AxisConstraints(v, v)
        }
        // Range, or Fill with no bound to fill: intersect with the incoming range
        val a = lo.coerceIn(inMin, inMax)
        val b = hi.coerceIn(a, inMax)
        return AxisConstraints(a, b)
    }

    val w = constrainAxis(width, minWidth, maxWidth)
    val h = constrainAxis(height, minHeight, maxHeight)
    return Constraints(w.min, w.max, h.min, h.max)
}

sealed interface LengthType {
    object Fixed : LengthType
    object Variable : LengthType
}

typealias Dp = LengthOrDp<LengthType.Fixed>
typealias Length = LengthOrDp<*>

/**
 * A length range in dp, packed as two non-negative floats `min | max` in one Long, like Compose's `DpSize`.
 * Since neither half can be negative, their sign bits are free for flags:
 * - bit 63 (sign of `min`): Fill
 * - bit 31 (sign of `max`): unused, reserved for a future kind
 *
 * Unbounded is [Float.POSITIVE_INFINITY].
 *
 * The type [T] is just a type safety trick so we can use a value class but have [Dp] still be an instance of [Length],
 * it gets erased and correctly compiled to just a long.
 */
@JvmInline
value class LengthOrDp<T : LengthType>(val bits: Long) {
    val isFill: Boolean get() = bits and FILL_BIT != 0L
    val min: Float get() = Float.fromBits((bits ushr 32).toInt() and ABS)
    val max: Float get() = Float.fromBits(bits.toInt() and ABS)

    fun atMost(other: Dp): Length = of<LengthType.Variable>(isFill, min, other.value)
    fun atLeast(other: Dp): Length = of<LengthType.Variable>(isFill, other.value, max)

    /** `4.dp..16.dp`, or `Fill..16.dp` which keeps the Fill flag. */
    operator fun rangeTo(other: Length): Length = of<LengthType.Variable>(isFill, min, other.max)

    /**
     * Examples: `16dp`, `4dp..16dp`, `4dp..∞`, `Wrap`, `Fill`, `Fill(4dp..16dp)`.
     */
    override fun toString(): String {
        fun fmt(v: Float) = when {
            v == Float.POSITIVE_INFINITY -> "∞"
            v % 1f == 0f -> "${v.toInt()}dp"
            else -> "${v}dp"
        }

        val range = if (min == max) fmt(min) else "${fmt(min)}..${fmt(max)}"
        val unconstrained = min == 0f && max == Float.POSITIVE_INFINITY
        return when {
            isFill -> if (unconstrained) "Fill" else "Fill($range)"
            else -> if (unconstrained) "Wrap" else range
        }
    }

    companion object {
        /** [T] is inferred from the expected type, so no cast is needed to get a [Dp]. */
        fun <T : LengthType> of(fill: Boolean, min: Float, max: Float): LengthOrDp<T> {
            require(min >= 0f && max >= 0f) { "Lengths must be non-negative, got $min..$max" } // also rejects NaN
            // Masking also clears the sign bit of -0f
            val hi = (min.toRawBits() and ABS).toLong() shl 32
            val lo = (max.toRawBits() and ABS).toLong()
            return LengthOrDp(hi or lo or (if (fill) FILL_BIT else 0L))
        }
    }
}

/** The dp value of an exact length. */
val Dp.value: Float get() = min

operator fun Dp.plus(other: Dp): Dp = (value + other.value).dp
operator fun Dp.times(factor: Float): Dp = (value * factor).dp
operator fun Dp.div(factor: Float): Dp = (value / factor).dp

val Float.dp: Dp get() = Length.of(false, this, this)
val Int.dp: Dp get() = toFloat().dp
val Double.dp: Dp get() = toFloat().dp

val Wrap: Length = Length.of<LengthType.Variable>(false, 0f, Float.POSITIVE_INFINITY)
val Fill: Length = Length.of<LengthType.Variable>(true, 0f, Float.POSITIVE_INFINITY)
