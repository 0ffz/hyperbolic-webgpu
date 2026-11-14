package me.dvyy.engine.ui.layout

import kotlin.jvm.JvmInline

@JvmInline
value class AxisConstraints(val bits: Long) {
    val min: Int get() = (bits ushr 32).toInt()
    val max: Int get() = bits.toInt()

    fun coerce(value: Int) = value.coerceIn(min, max)
}

fun axisConstraints(min: Int, max: Int) = AxisConstraints((min.toLong() shl 32) or (max.toLong() and 0xFFFF_FFFFL))
fun axisConstraints(exact: Int) = axisConstraints(exact, exact)