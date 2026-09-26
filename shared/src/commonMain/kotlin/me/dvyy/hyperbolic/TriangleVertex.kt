package me.dvyy.hyperbolic

import me.dvyy.engine.structs.Ref
import me.dvyy.engine.structs.Struct
import me.dvyy.engine.structs.Vec4fStruct
import me.dvyy.memorysegment.MemorySegment
import me.dvyy.memorysegment.getInt
import me.dvyy.memorysegment.setInt

object HypQuad : Struct<HypQuad> {
    override val byteSize = 32
}

val Ref<HypQuad>.rect get() = Ref<Vec4fStruct>(offset + 0)

context(m: MemorySegment)
var Ref<HypQuad>.normalStart
    get() = m.getInt(offset + 16)
    set(value) = m.setInt(offset + 16, value)


context(m: MemorySegment)
var Ref<HypQuad>.normalCount
    get() = m.getInt(offset + 16 + 4)
    set(value) = m.setInt(offset + 16 + 4, value)
