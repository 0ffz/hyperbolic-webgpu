import me.dvyy.memorysegment.MemorySegment
import me.dvyy.memorysegment.SegmentWrapper
import me.dvyy.memorysegment.slice
import kotlin.jvm.JvmInline

@JvmInline
value class UiQuad(override val segment: MemorySegment) : SegmentWrapper {
    val rect get() = Vec4fStruct(segment.slice(0, 16))
    val color get() = Vec4fStruct(segment.slice(16, 16))

    companion object : StructLayout {
        override val byteSize = 32uL
        override val members: List<StructLayout> = listOf(
            Vec4fStruct,
            Vec4fStruct,
        )
    }
}
