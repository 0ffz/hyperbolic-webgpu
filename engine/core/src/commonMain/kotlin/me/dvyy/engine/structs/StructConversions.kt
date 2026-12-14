package me.dvyy.engine.structs

import io.ygdrasil.webgpu.Color
import me.dvyy.engine.math.Mat4
import me.dvyy.engine.math.Vec3
import me.dvyy.memorysegment.MemorySegment
import me.dvyy.memorysegment.setFloat
import me.dvyy.slang.structs.*

// Writes engine types into the slang runtime's structs, which don't know about the engine.

context(_: MemorySegment)
operator fun Ref<Vec3fStruct>.invoke(point: Vec3<*>) {
    this.x = point.x.toFloat()
    this.y = point.y.toFloat()
    this.z = point.z.toFloat()
}

context(_: MemorySegment)
operator fun Ref<Vec4fStruct>.invoke(color: Color) {
    x = color.r.toFloat()
    y = color.g.toFloat()
    z = color.b.toFloat()
    w = color.a.toFloat()
}

/** Writes [matrix] narrowed to floats, column-major (see the slang codegen's AGENTS.md on majorness). */
context(m: MemorySegment)
fun Ref<Mat4x4fStruct>.write(matrix: Mat4<*, *>) {
    matrix.toColumnMajorFloats().forEachIndexed { index, f ->
        m.setFloat(offset + 4 * index, f)
    }
}
