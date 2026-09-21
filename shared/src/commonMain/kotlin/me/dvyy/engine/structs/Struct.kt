package me.dvyy.engine.structs

import me.dvyy.memorysegment.SegmentWrapper

interface Struct<out T: SegmentWrapper> {
    val members: List<Struct<*>>
    val byteSize: ULong
    val alignment: ULong get() = byteSize

    object Float : Struct<SegmentWrapper> {
        override val members: List<Struct<*>> = listOf()
        override val byteSize: ULong = 4uL
        override val alignment: ULong = 4uL
    }
}