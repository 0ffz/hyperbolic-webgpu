package me.dvyy.engine.ui.layout

import me.dvyy.engine.structs.*
import me.dvyy.memorysegment.MemorySegment
import me.dvyy.memorysegment.getInt
import me.dvyy.memorysegment.setInt

/**
 * Layout node: rect (vec4i, 16) + parent, end, drawPre, drawPost, drawPreTail, drawPostTail (6 x i32, 24) = 40 bytes,
 * padded up to the 16 byte alignment of the vec4i, leaving 8 bytes free.
 */
object LayoutStruct : Struct<LayoutStruct> {
    override val byteSize = 48
    override val alignment = 16
}

val Ref<LayoutStruct>.rect get() = Ref<Vec4iStruct>(offset + 0)

context(m: MemorySegment)
var Ref<LayoutStruct>.x
    get() = rect.x
    set(value) {
        rect.x = value
    }

context(m: MemorySegment)
var Ref<LayoutStruct>.y
    get() = rect.y
    set(value) {
        rect.y = value
    }

context(m: MemorySegment)
var Ref<LayoutStruct>.width
    get() = rect.z
    set(value) {
        rect.z = value
    }

context(m: MemorySegment)
var Ref<LayoutStruct>.height
    get() = rect.w
    set(value) {
        rect.w = value
    }

context(m: MemorySegment)
var Ref<LayoutStruct>.parent: Int
    get() = m.getInt(offset + 16)
    set(value) = m.setInt(offset + 16, value)

context(m: MemorySegment)
var Ref<LayoutStruct>.end: Int
    get() = m.getInt(offset + 20)
    set(value) = m.setInt(offset + 20, value)

/** Index in draw command buffer for drawing BEFORE child draws */
context(m: MemorySegment)
var Ref<LayoutStruct>.drawPre: Int
    get() = m.getInt(offset + 24)
    set(value) = m.setInt(offset + 24, value)

/** Index in draw command buffer for drawing AFTER child draws */
context(m: MemorySegment)
var Ref<LayoutStruct>.drawPost: Int
    get() = m.getInt(offset + 28)
    set(value) = m.setInt(offset + 28, value)

/** Index in draw command buffer of the last command in the [drawPre] list, used to append in O(1) */
context(m: MemorySegment)
var Ref<LayoutStruct>.drawPreTail: Int
    get() = m.getInt(offset + 32)
    set(value) = m.setInt(offset + 32, value)

/** Index in draw command buffer of the last command in the [drawPost] list, used to append in O(1) */
context(m: MemorySegment)
var Ref<LayoutStruct>.drawPostTail: Int
    get() = m.getInt(offset + 36)
    set(value) = m.setInt(offset + 36, value)
