package me.dvyy.engine.ui

import me.dvyy.engine.structs.Struct
import me.dvyy.engine.structs.Vec4fStruct
import me.dvyy.memorysegment.MemorySegment
import me.dvyy.memorysegment.SegmentWrapper
import me.dvyy.memorysegment.slice
import kotlin.jvm.JvmInline

@JvmInline
value class UiQuad(override val segment: MemorySegment) : SegmentWrapper {
    val rect get() = Vec4fStruct(segment.slice(0, 16))
    val color get() = Vec4fStruct(segment.slice(16, 16))
    val atlasBounds get() = Vec4fStruct(segment.slice(32, 16))

    companion object : Struct<UiQuad> {
        override val byteSize = 16uL * 3uL
        override fun wrap(segment: MemorySegment): UiQuad = UiQuad(segment)

        override val members = listOf(
            Vec4fStruct,
            Vec4fStruct,
            Vec4fStruct,
        )
    }
}
