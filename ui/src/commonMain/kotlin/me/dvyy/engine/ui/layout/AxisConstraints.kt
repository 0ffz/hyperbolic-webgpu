package me.dvyy.engine.ui.layout

import kotlin.jvm.JvmInline

//TODO should be possible to fully replace with Compose's Constraints class, only used in one place
@JvmInline
value class AxisConstraints(val bits: Long) {
    val min: Int get() = (bits ushr 32).toInt()
    val max: Int get() = bits.toInt()
}

fun packInts(a: Int, b: Int): Long = (a.toLong() shl 32) or (b.toLong() and 0xFFFF_FFFFL)

fun AxisConstraints(min: Int, max: Int) = AxisConstraints(packInts(min, max))
fun AxisConstraints(exact: Int) = AxisConstraints(exact, exact)
