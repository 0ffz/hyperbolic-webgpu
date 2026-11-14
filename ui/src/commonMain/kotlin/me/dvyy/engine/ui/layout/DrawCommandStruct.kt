package me.dvyy.engine.ui.layout

import me.dvyy.engine.structs.Ref
import me.dvyy.engine.structs.Struct
import me.dvyy.generated.shaders.UiQuad
import me.dvyy.memorysegment.MemorySegment
import me.dvyy.memorysegment.getInt
import me.dvyy.memorysegment.setInt

/**
 * A [UiQuad] plus the index of the next draw command, 96 + 4 bytes padded up to the 16 byte alignment.
 */
object DrawCommandStruct : Struct<DrawCommandStruct> {
    override val byteSize = 112
    override val alignment = 16
}

val Ref<DrawCommandStruct>.quad get() = Ref<UiQuad>(offset + 0)

/** Index of the next draw command in the buffer. */
context(m: MemorySegment)
var Ref<DrawCommandStruct>.next: Int
    get() = m.getInt(offset + 96)
    set(value) = m.setInt(offset + 96, value)
