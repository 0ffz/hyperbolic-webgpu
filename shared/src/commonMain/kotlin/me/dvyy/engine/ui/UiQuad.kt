package me.dvyy.engine.ui

import me.dvyy.engine.structs.Struct
import me.dvyy.engine.structs.Vec4fStruct
import me.dvyy.memorysegment.*
import kotlin.jvm.JvmInline

@JvmInline
value class UiQuad(override val segment: MemorySegment) : SegmentWrapper {
    val rect get() = Vec4fStruct(segment.slice(0, 16))
    val color get() = Vec4fStruct(segment.slice(16, 16))
    val borderColor get() = Vec4fStruct(segment.slice(32, 16))
    val atlasBounds get() = Vec4fStruct(segment.slice(32 + 16, 16))
    var cornerRadius
        get() = segment.getFloat(32 + 16 + 16)
        set(value) = segment.setFloat(32 + 16 + 16, value)
    var borderWidth
        get() = segment.getFloat(32 + 16 + 16 + 4)
        set(value) = segment.setFloat(32 + 16 + 16 + 4, value)

    companion object : Struct<UiQuad> {
        override val byteSize = 16uL * 4uL + 16uL
        override fun wrap(segment: MemorySegment): UiQuad = UiQuad(segment)

        override val members = listOf(
            Vec4fStruct,
            Vec4fStruct,
            Vec4fStruct,
        )
    }
}
