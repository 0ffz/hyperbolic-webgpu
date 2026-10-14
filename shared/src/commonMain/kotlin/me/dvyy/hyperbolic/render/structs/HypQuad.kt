package me.dvyy.hyperbolic.render.structs

import me.dvyy.engine.structs.Ref
import me.dvyy.engine.structs.Struct
import me.dvyy.engine.structs.Vec4fStruct
import me.dvyy.memorysegment.MemorySegment
import me.dvyy.memorysegment.getInt
import me.dvyy.memorysegment.setInt

object HypQuad : Struct<HypQuad> {
    override val byteSize = 32 + 16
}

val Ref<HypQuad>.rect get() = Ref<Vec4fStruct>(offset + 0)
val Ref<HypQuad>.color get() = Ref<Vec4fStruct>(offset + 16)

context(m: MemorySegment)
var Ref<HypQuad>.normalStart
    get() = m.getInt(offset + 32)
    set(value) = m.setInt(offset + 32, value)


context(m: MemorySegment)
var Ref<HypQuad>.normalCount
    get() = m.getInt(offset + 32 + 4)
    set(value) = m.setInt(offset + 32 + 4, value)
