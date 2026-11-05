package me.dvyy.engine.structs

import me.dvyy.hyperbolic.model.geometry.Mat4
import me.dvyy.memorysegment.MemorySegment
import me.dvyy.memorysegment.setFloat

object Mat4x4fStruct : Struct<Mat4x4fStruct> {
    override val byteSize = 16 * 4
    override val alignment = 16
}

/** Writes [matrix] narrowed to floats, column-major (see slang-codegen's AGENTS.md on majorness). */
context(m: MemorySegment)
fun Ref<Mat4x4fStruct>.write(matrix: Mat4<*, *>) {
    matrix.toColumnMajorFloats().forEachIndexed { index, f ->
        m.setFloat(offset + 4 * index, f)
    }
}
