package me.dvyy.engine.structs

import korlibs.math.geom.Matrix4
import me.dvyy.memorysegment.MemorySegment
import me.dvyy.memorysegment.getFloat
import me.dvyy.memorysegment.setFloat

object Mat4x4fStruct : Struct<Mat4x4fStruct> {
    override val byteSize = 16 * 4
    override val alignment = 16
}

context(m: MemorySegment)
fun Ref<Mat4x4fStruct>.write(matrix: Matrix4) {
    matrix.copyToColumns().forEachIndexed { index, f ->
        m.setFloat(offset + 4 * index, f)
    }
}

context(m: MemorySegment)
fun Ref<Mat4x4fStruct>.read(): Matrix4 {
    return Matrix4.fromRows(FloatArray(Mat4x4fStruct.byteSize / 4) { m.getFloat(offset + 4 * it) })
}
