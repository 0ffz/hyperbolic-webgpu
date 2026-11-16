package me.dvyy.engine.ui.layout

import kotlin.jvm.JvmInline

//TODO should be possible to fully replace with Compose's Constraints class, only used in one place
@JvmInline
value class AxisConstraints(val bits: Long) {
    val min: Int get() = (bits ushr 32).toInt()
    val max: Int get() = bits.toInt()
}

fun AxisConstraints(min: Int, max: Int) = AxisConstraints((min.toLong() shl 32) or (max.toLong() and 0xFFFF_FFFFL))
fun AxisConstraints(exact: Int) = AxisConstraints(exact, exact)
