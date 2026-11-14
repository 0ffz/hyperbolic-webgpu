package me.dvyy.engine.ui.layout

import kotlin.jvm.JvmInline
import kotlin.math.abs

private const val FIELD = 0x3FFF_FFFFL
const val UNBOUNDED = 0x3FFF_FFFF
const val RANGE = 0
const val FILL = 1

@JvmInline
value class Length(val bits: Long) {
    val kind: Int get() = (bits ushr 61).toInt()
    val isPx: Boolean get() = (bits ushr 60) and 1L == 1L
    val min: Int get() = ((bits ushr 30) and FIELD).toInt()
    val max: Int get() = (bits and FIELD).toInt()

    fun atMost(other: Length): Length = Length.of(kind, isPx, min, other.min)
    fun atLeast(other: Length): Length = Length.of(kind, isPx, other.min, max)

    operator fun rangeTo(other: Length): Length {
        require(isPx == other.isPx) { "Mixed units in a range" }
        return Length.of(RANGE, isPx, min, other.max)
    }

    /**
     * Examples: `16dp`, `4dp..16dp`, `4dp..∞`, `Wrap`, `Fill`, `Fill(4dp..16dp)`.
     */
    override fun toString(): String {
        val unit = if (isPx) "px" else "dp"
        fun fmt(v: Int) = if (v == UNBOUNDED) "∞" else "$v$unit"
        val range = when {
            min == max -> fmt(min)
            else -> "${fmt(min)}..${fmt(max)}"
        }
        val unconstrained = min == 0 && max == UNBOUNDED
        return when (kind) {
            RANGE -> if (unconstrained) "Wrap" else range
            FILL -> if (unconstrained) "Fill" else "Fill($range)"
            else -> "Length(kind=$kind, $range)"
        }
    }

    companion object {
        fun of(kind: Int, px: Boolean, min: Int, max: Int) = Length(
            (kind.toLong() shl 61) or
                    ((if (px) 1L else 0L) shl 60) or
                    ((min.toLong() and FIELD) shl 30) or
                    (max.toLong() and FIELD)
        )
    }
}

val Int.dp: Length get() {
    require(this >= 0) { "Fixed length must be non-negative, got $this.dp" }
    return Length.of(RANGE, false, this, this)
}
val Double.dp: Length get() =  this.toInt().dp
val Float.dp: Length get() = this.toInt().dp
val Wrap = Length.of(RANGE, false, 0, UNBOUNDED)
val Fill = Length.of(FILL, false, 0, UNBOUNDED)