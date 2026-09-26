package me.dvyy.engine.ui

import me.dvyy.engine.structs.Ref
import me.dvyy.engine.structs.Struct
import me.dvyy.engine.structs.Vec4fStruct
import me.dvyy.memorysegment.MemorySegment
import me.dvyy.memorysegment.getFloat
import me.dvyy.memorysegment.setFloat

sealed interface UiQuad {
    companion object : Struct<UiQuad> {
        override val byteSize = 16 * 4 + 16
    }
}

val Ref<UiQuad>.rect get() = Ref<Vec4fStruct>(offset + 0)
val Ref<UiQuad>.color get() = Ref<Vec4fStruct>(offset + 16)
val Ref<UiQuad>.borderColor get() = Ref<Vec4fStruct>(offset + 32)
val Ref<UiQuad>.atlasBounds get() = Ref<Vec4fStruct>(offset + 32 + 16)

context(m: MemorySegment)
var Ref<UiQuad>.cornerRadius
    get() = m.getFloat(offset + 32 + 16 + 16)
    set(value) = m.setFloat(offset + 32 + 16 + 16, value)

context(m: MemorySegment)
var Ref<UiQuad>.borderWidth
    get() = m.getFloat(offset + 32 + 16 + 16 + 4)
    set(value) = m.setFloat(offset + 32 + 16 + 16 + 4, value)
