package me.dvyy.memorysegment

import org.khronos.webgl.ArrayBuffer
import org.khronos.webgl.DataView
import org.khronos.webgl.Uint8Array

actual sealed interface MemorySegment {
    val view: DataView

    value class View(override val view: DataView) : MemorySegment
}

// TODO we always use little endian for webgl, though we might want a way for this to be configurable for a general api,
//  should we just expose this in the interface, I think value class View always gets wrapped since we access it via the parent interface anyways?
actual fun MemorySegment.getByte(byteOffset: Int): Byte {
    return view.getInt8(byteOffset)
}

actual fun MemorySegment.getShort(byteOffset: Int): Short {
    return view.getInt16(byteOffset, littleEndian = true)
}

actual fun MemorySegment.getInt(byteOffset: Int): Int {
    return view.getInt32(byteOffset, littleEndian = true)
}

actual fun MemorySegment.getFloat(byteOffset: Int): Float {
    return view.getFloat32(byteOffset, littleEndian = true)
}

actual fun MemorySegment.getDouble(byteOffset: Int): Double {
    return view.getFloat64(byteOffset, littleEndian = true)
}

actual fun MemorySegment.setByte(byteOffset: Int, value: Byte) {
    view.setInt8(byteOffset, value)
}

actual fun MemorySegment.setShort(byteOffset: Int, value: Short) {
    view.setInt16(byteOffset, value, littleEndian = true)
}

actual fun MemorySegment.setInt(byteOffset: Int, value: Int) {
    view.setInt32(byteOffset, value, littleEndian = true)
}

actual fun MemorySegment.setFloat(byteOffset: Int, value: Float) {
    view.setFloat32(byteOffset, value, littleEndian = true)
}

actual fun MemorySegment.setDouble(byteOffset: Int, value: Double) {
    view.setFloat64(byteOffset, value, littleEndian = true)
}

actual fun MemorySegment.slice(
    offset: Int,
    newSize: Int,
): MemorySegment {
    return MemorySegment.View(DataView(view.buffer, byteOffset = view.byteOffset + offset, byteLength = newSize))
}

actual fun MemorySegment.copy(
    srcOffset: Long,
    destination: MemorySegment,
    dstOffset: Long,
    bytes: Long,
) {
    val sourceSegment = Uint8Array(view.buffer, srcOffset.toInt(), bytes.toInt())
    Uint8Array(destination.view.buffer, dstOffset.toInt(), bytes.toInt()).set(sourceSegment)
}

actual val MemorySegment.byteSize: ULong get() = view.byteLength.toULong()
actual fun memorySegmentOf(length: Int): MemorySegment {
    return MemorySegment.View(DataView(ArrayBuffer(length)))
}