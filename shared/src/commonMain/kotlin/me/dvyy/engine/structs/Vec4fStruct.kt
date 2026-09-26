package me.dvyy.engine.structs

import io.ygdrasil.webgpu.Color
import me.dvyy.memorysegment.MemorySegment
import me.dvyy.memorysegment.getFloat
import me.dvyy.memorysegment.setFloat

sealed interface Vec4fStruct {
    companion object : Struct<Vec4fStruct> {
        override val byteSize = 16
        override val alignment = 16
    }
}

context(m: MemorySegment)
var Ref<Vec4fStruct>.x: Float
    get() = m.getFloat(offset + 0)
    set(value) = m.setFloat(offset + 0, value)

context(m: MemorySegment)
var Ref<Vec4fStruct>.y: Float
    get() = m.getFloat(offset + 4)
    set(value) = m.setFloat(offset + 4, value)

context(m: MemorySegment)
var Ref<Vec4fStruct>.z: Float
    get() = m.getFloat(offset + 8)
    set(value) = m.setFloat(offset + 8, value)

context(m: MemorySegment)
var Ref<Vec4fStruct>.w: Float
    get() = m.getFloat(offset + 12)
    set(value) = m.setFloat(offset + 12, value)

context(_: MemorySegment)
operator fun Ref<Vec4fStruct>.invoke(color: Color) {
    x = color.r.toFloat()
    y = color.g.toFloat()
    z = color.b.toFloat()
    w = color.a.toFloat()
}
