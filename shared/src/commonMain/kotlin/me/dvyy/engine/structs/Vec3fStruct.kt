package me.dvyy.engine.structs

import me.dvyy.memorysegment.MemorySegment
import me.dvyy.memorysegment.getFloat
import me.dvyy.memorysegment.setFloat

sealed interface Vec3fStruct {
    companion object : Struct<Vec3fStruct> {
        override val byteSize = 12
        override val alignment = 16
    }
}

context(m: MemorySegment)
var Ref<Vec3fStruct>.x: Float
    get() = m.getFloat(offset + 0)
    set(value) = m.setFloat(offset + 0, value)

context(m: MemorySegment)
var Ref<Vec3fStruct>.y: Float
    get() = m.getFloat(offset + 4)
    set(value) = m.setFloat(offset + 4, value)

context(m: MemorySegment)
var Ref<Vec3fStruct>.z: Float
    get() = m.getFloat(offset + 8)
    set(value) = m.setFloat(offset + 8, value)
