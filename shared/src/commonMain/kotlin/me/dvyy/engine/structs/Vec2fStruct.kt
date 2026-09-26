package me.dvyy.engine.structs

import me.dvyy.memorysegment.MemorySegment
import me.dvyy.memorysegment.getFloat
import me.dvyy.memorysegment.setFloat

sealed interface Vec2fStruct {
    companion object : Struct<Vec2fStruct> {
        override val byteSize = 8
        override val alignment = 8
    }
}

context(m: MemorySegment)
var Ref<Vec2fStruct>.x: Float
    get() = m.getFloat(offset + 0)
    set(value) = m.setFloat(offset + 0, value)

context(m: MemorySegment)
var Ref<Vec2fStruct>.y: Float
    get() = m.getFloat(offset + 4)
    set(value) = m.setFloat(offset + 4, value)

context(_: MemorySegment)
operator fun Ref<Vec2fStruct>.invoke(x: Float, y: Float) {
    this.x = x
    this.y = y
}
