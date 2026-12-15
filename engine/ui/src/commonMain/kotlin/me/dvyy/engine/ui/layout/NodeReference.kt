package me.dvyy.engine.ui.layout

import kotlin.jvm.JvmInline

@JvmInline
value class NodeReference(val bits: Long) {
    val layer: Int get() = (bits ushr 32).toInt()
    val nodeId: Int get() = bits.toInt()

    constructor(layer: Int, nodeId: Int) : this(packInts(layer, nodeId))
}