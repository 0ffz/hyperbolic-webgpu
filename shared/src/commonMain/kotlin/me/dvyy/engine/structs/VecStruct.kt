package me.dvyy.engine.structs

import io.ygdrasil.webgpu.Color
import korlibs.math.geom.Matrix4
import me.dvyy.memorysegment.MemorySegment
import me.dvyy.memorysegment.SegmentWrapper
import me.dvyy.memorysegment.getFloat
import me.dvyy.memorysegment.setFloat
import kotlin.jvm.JvmInline

@JvmInline
value class Mat4x4fStruct(override val segment: MemorySegment) : SegmentWrapper {
    fun write(matrix: Matrix4) {
        matrix.copyToColumns().forEachIndexed { index, f ->
            segment.setFloat(4 * index, f)
        }
    }

    fun read(): Matrix4 {
        TODO()
    }

    companion object : Struct<Mat4x4fStruct> {
        override val byteSize = 16uL * 4uL
        override val alignment = 16uL
        override val members: List<Struct<*>> = listOf(/*Struct.Float, Struct.Float*/)
        override fun wrap(segment: MemorySegment): Mat4x4fStruct = Mat4x4fStruct(segment)
    }
}

@JvmInline
value class Vec2fStruct(override val segment: MemorySegment) : SegmentWrapper {
    var x
        get() = segment.getFloat(0)
        set(value) = segment.setFloat(0, value)
    var y
        get() = segment.getFloat(4)
        set(value) = segment.setFloat(4, value)

    operator fun invoke(x: Float, y: Float) {
        this.x = x
        this.y = y
    }

    companion object : Struct<Vec2fStruct> {
        override val byteSize = 8uL
        override val alignment = 8uL
        override val members = listOf(Struct.Float, Struct.Float)
        override fun wrap(segment: MemorySegment): Vec2fStruct = Vec2fStruct(segment)
    }
}

@JvmInline
value class Vec3fStruct(override val segment: MemorySegment) : SegmentWrapper {
    var x
        get() = segment.getFloat(0)
        set(value) = segment.setFloat(0, value)
    var y
        get() = segment.getFloat(4)
        set(value) = segment.setFloat(4, value)
    var z
        get() = segment.getFloat(8)
        set(value) = segment.setFloat(8, value)

    companion object : Struct<Vec3fStruct> {
        override val byteSize = 12uL
        override val alignment = 16uL
        override val members = listOf(Struct.Float, Struct.Float, Struct.Float)
        override fun wrap(segment: MemorySegment): Vec3fStruct = Vec3fStruct(segment)
    }
}

@JvmInline
value class Vec4fStruct(override val segment: MemorySegment) : SegmentWrapper {
    var x
        get() = segment.getFloat(0)
        set(value) = segment.setFloat(0, value)
    var y
        get() = segment.getFloat(4)
        set(value) = segment.setFloat(4, value)
    var z
        get() = segment.getFloat(8)
        set(value) = segment.setFloat(8, value)
    var w
        get() = segment.getFloat(12)
        set(value) = segment.setFloat(12, value)

    operator fun invoke(color: Color) {
        x = color.r.toFloat()
        y = color.g.toFloat()
        z = color.b.toFloat()
        w = color.a.toFloat()
    }
    companion object : Struct<Vec4fStruct> {
        override val byteSize = 16uL
        override val alignment = 16uL
        override val members = listOf(Struct.Float, Struct.Float, Struct.Float, Struct.Float)
        override fun wrap(segment: MemorySegment): Vec4fStruct = Vec4fStruct(segment)
    }
}