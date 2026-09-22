package me.dvyy.hyperbolic

import me.dvyy.engine.structs.Mat4x4fStruct
import me.dvyy.engine.structs.Struct
import me.dvyy.engine.structs.Vec2fStruct
import me.dvyy.memorysegment.MemorySegment
import me.dvyy.memorysegment.SegmentWrapper
import me.dvyy.memorysegment.slice
import kotlin.jvm.JvmInline

@JvmInline
value class CameraUniforms(override val segment: MemorySegment) : SegmentWrapper {
    val matrix get() = Mat4x4fStruct(segment.slice(0, 64))
    val viewport get() = Vec2fStruct(segment.slice(64, 8))
    companion object: Struct<CameraUniforms> {
        override val members = listOf(Vec2fStruct.Companion)
        override val byteSize = 64uL + 16uL // uniform buffer alignment
        override fun wrap(segment: MemorySegment): CameraUniforms = CameraUniforms(segment)
    }
}