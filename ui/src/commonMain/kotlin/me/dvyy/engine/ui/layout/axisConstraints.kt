package me.dvyy.engine.ui.layout

import androidx.compose.ui.unit.Constraints
import kotlin.jvm.JvmInline

@JvmInline
value class AxisConstraints(val bits: Long) {
    val min: Int get() = (bits ushr 32).toInt()
    val max: Int get() = bits.toInt()

    fun coerce(value: Int) = value.coerceIn(min, max)
}
val test = Constraints()
fun axisConstraints(min: Int, max: Int) = AxisConstraints((min.toLong() shl 32) or (max.toLong() and 0xFFFF_FFFFL))
fun axisConstraints(exact: Int) = axisConstraints(exact, exact)

operator fun AxisConstraints.minus(value: Int) = axisConstraints(min - value, max - value)