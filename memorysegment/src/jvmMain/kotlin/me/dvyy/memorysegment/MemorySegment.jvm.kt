package me.dvyy.memorysegment

import java.lang.foreign.Arena
import java.lang.foreign.MemorySegment
import java.lang.foreign.ValueLayout

actual typealias MemorySegment = MemorySegment

actual fun MemorySegment.getByte(byteOffset: Int): Byte {
    return get(ValueLayout.JAVA_BYTE, byteOffset.toLong())
}

actual fun MemorySegment.getShort(byteOffset: Int): Short {
    return get(ValueLayout.JAVA_SHORT, byteOffset.toLong())
}

actual fun MemorySegment.getInt(byteOffset: Int): Int {
    return get(ValueLayout.JAVA_INT, byteOffset.toLong())
}

actual fun MemorySegment.getFloat(byteOffset: Int): Float {
    return get(ValueLayout.JAVA_FLOAT, byteOffset.toLong())
}

actual fun MemorySegment.getDouble(byteOffset: Int): Double {
    return get(ValueLayout.JAVA_DOUBLE, byteOffset.toLong())
}

actual fun MemorySegment.setByte(byteOffset: Int, value: Byte) {
    return set(ValueLayout.JAVA_BYTE, byteOffset.toLong(), value)
}

actual fun MemorySegment.setShort(byteOffset: Int, value: Short) {
    return set(ValueLayout.JAVA_SHORT, byteOffset.toLong(), value)
}

actual fun MemorySegment.setInt(byteOffset: Int, value: Int) {
    return set(ValueLayout.JAVA_INT, byteOffset.toLong(), value)
}

actual fun MemorySegment.setFloat(byteOffset: Int, value: Float) {
    return set(ValueLayout.JAVA_FLOAT, byteOffset.toLong(), value)
}

actual fun MemorySegment.setDouble(byteOffset: Int, value: Double) {
    return set(ValueLayout.JAVA_DOUBLE, byteOffset.toLong(), value)
}

actual fun MemorySegment.slice(offset: Int, newSize: Int): MemorySegment {
    return asSlice(offset.toLong(), newSize.toLong())
}

actual fun MemorySegment.copy(srcOffset: Long, destination: MemorySegment, dstOffset: Long, bytes: Long) {
    MemorySegment.copy(this, srcOffset, destination, dstOffset, bytes)
}

actual val me.dvyy.memorysegment.MemorySegment.byteSize: ULong get() = this.byteSize().toULong()
actual fun memorySegmentOf(length: Int): me.dvyy.memorysegment.MemorySegment {
    return Arena.ofAuto().allocate(length.toLong())
}