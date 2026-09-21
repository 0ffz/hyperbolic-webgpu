package me.dvyy.memorysegment

expect sealed interface MemorySegment

expect fun MemorySegment.slice(offset: Int, newSize: Int): MemorySegment
expect fun MemorySegment.copy(srcOffset: Long, destination: MemorySegment, dstOffset: Long, bytes: Long)
fun MemorySegment.copyTo(destination: MemorySegment) = copy(0, destination, 0, byteSize.toLong())

expect val MemorySegment.byteSize: ULong
expect fun MemorySegment.getByte(byteOffset: Int): Byte
expect fun MemorySegment.getShort(byteOffset: Int): Short
expect fun MemorySegment.getInt(byteOffset: Int): Int
expect fun MemorySegment.getFloat(byteOffset: Int): Float
expect fun MemorySegment.getDouble(byteOffset: Int): Double
expect fun MemorySegment.setByte(byteOffset: Int, value: Byte)
expect fun MemorySegment.setShort(byteOffset: Int, value: Short)
expect fun MemorySegment.setInt(byteOffset: Int, value: Int)
expect fun MemorySegment.setFloat(byteOffset: Int, value: Float)
expect fun MemorySegment.setDouble(byteOffset: Int, value: Double)

expect fun memorySegmentOf(length: Int): MemorySegment

fun FloatArray.asMemorySegment(): MemorySegment {
    val segment = memorySegmentOf(size * 4)
    for(i in indices) {
        segment.setFloat(i * 4, this[i])
    }
    return segment
}
fun IntArray.asMemorySegment(): MemorySegment {
    val segment = memorySegmentOf(size * 4)
    for(i in indices) {
        segment.setInt(i * 4, this[i])
    }
    return segment
}
fun ByteArray.asMemorySegment(): MemorySegment {
    val segment = memorySegmentOf(size)
    for(i in indices) {
        segment.setByte(i, this[i])
    }
    return segment
}
interface SegmentWrapper {
    val segment: MemorySegment
}

fun MemorySegment.wrap() = object:SegmentWrapper {
    override val segment: MemorySegment = this@wrap
}
inline operator fun <T : SegmentWrapper> T.invoke(block: T.() -> Unit) {
    apply { block(this) }
}



class Ptr<T : SegmentWrapper>(
    override val segment: MemorySegment,
    val itemSize: ULong,
    val wrap: (MemorySegment) -> T,
): SegmentWrapper {
    val byteSize get() = segment.byteSize
    val count: UInt get() = (byteSize / itemSize).toUInt()
    operator fun get(index: Int): T = wrap(segment.slice(itemSize.toInt() * index, itemSize.toInt()))
    operator fun set(index: Int, value: T) {
        value.segment.copy(0, segment, index * itemSize.toLong(), itemSize.toLong())
    }
}
