import me.dvyy.memorysegment.MemorySegment
import me.dvyy.memorysegment.SegmentWrapper
import me.dvyy.memorysegment.getFloat
import me.dvyy.memorysegment.setFloat
import kotlin.jvm.JvmInline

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

    companion object : StructLayout {
        override val byteSize = 8uL
        override val alignment = 8uL
        override val members = listOf(StructLayout.FloatLayout, StructLayout.FloatLayout)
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

    companion object : StructLayout {
        override val byteSize = 12uL
        override val alignment = 16uL
        override val members = listOf(StructLayout.FloatLayout, StructLayout.FloatLayout, StructLayout.FloatLayout)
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

    companion object : StructLayout {
        override val byteSize = 16uL
        override val alignment = 16uL
        override val members = listOf(StructLayout.FloatLayout, StructLayout.FloatLayout, StructLayout.FloatLayout, StructLayout.FloatLayout)
    }
}