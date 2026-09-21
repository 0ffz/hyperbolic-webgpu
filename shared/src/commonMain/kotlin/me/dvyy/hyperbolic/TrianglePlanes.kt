package me.dvyy.hyperbolic

import me.dvyy.engine.structs.Struct
import me.dvyy.engine.structs.Vec3fStruct
import me.dvyy.memorysegment.MemorySegment
import me.dvyy.memorysegment.SegmentWrapper
import me.dvyy.memorysegment.slice
import kotlin.jvm.JvmInline

@JvmInline
value class TrianglePlanes(override val segment: MemorySegment) : SegmentWrapper {
    val n0 get() = Vec3fStruct(segment.slice(0, 12))
    val n1 get() = Vec3fStruct(segment.slice(16, 12))
    val n2 get() = Vec3fStruct(segment.slice(32, 12))

    companion object : Struct<TrianglePlanes> {
        override val byteSize = 48uL
        override fun wrap(segment: MemorySegment): TrianglePlanes = TrianglePlanes(segment)

        override val members = listOf(
            Vec3fStruct.Companion,
            Vec3fStruct.Companion,
            Vec3fStruct.Companion,
        )
    }
}