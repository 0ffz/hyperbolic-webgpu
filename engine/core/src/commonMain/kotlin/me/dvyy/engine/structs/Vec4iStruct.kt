package me.dvyy.engine.structs

import me.dvyy.memorysegment.MemorySegment
import me.dvyy.memorysegment.getInt
import me.dvyy.memorysegment.setInt

object Vec4iStruct : Struct<Vec4iStruct> {
    override val byteSize = 16
    override val alignment = 16
}

context(m: MemorySegment)
var Ref<Vec4iStruct>.x: Int
    get() = m.getInt(offset + 0)
    set(value) = m.setInt(offset + 0, value)

context(m: MemorySegment)
var Ref<Vec4iStruct>.y: Int
    get() = m.getInt(offset + 4)
    set(value) = m.setInt(offset + 4, value)

context(m: MemorySegment)
var Ref<Vec4iStruct>.z: Int
    get() = m.getInt(offset + 8)
    set(value) = m.setInt(offset + 8, value)

context(m: MemorySegment)
var Ref<Vec4iStruct>.w: Int
    get() = m.getInt(offset + 12)
    set(value) = m.setInt(offset + 12, value)

context(_: MemorySegment)
operator fun Ref<Vec4iStruct>.invoke(x: Int, y: Int, z: Int, w: Int) {
    this.x = x
    this.y = y
    this.z = z
    this.w = w
}
