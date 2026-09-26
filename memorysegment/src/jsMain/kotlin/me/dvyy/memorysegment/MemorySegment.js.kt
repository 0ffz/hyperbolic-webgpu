package me.dvyy.memorysegment

import org.khronos.webgl.ArrayBuffer
import org.khronos.webgl.DataView
import org.khronos.webgl.Float32Array
import org.khronos.webgl.Int16Array
import org.khronos.webgl.Int32Array
import org.khronos.webgl.Int8Array
import org.khronos.webgl.get
import org.khronos.webgl.set

/**
 * A region of an [ArrayBuffer], accessed through typed array views that all alias the same bytes,
 * so ints and floats can be mixed freely in one segment.
 *
 * Typed arrays use host byte order, we require a little endian host (all WebGPU platforms are).
 * 4 byte values must be 4 byte aligned relative to the segment, as WGSL layouts already require.
 */
actual sealed interface MemorySegment {
    val buffer: ArrayBuffer
    val byteOffset: Int
    val byteLength: Int
    val i8: Int8Array
    val i16: Int16Array
    val i32: Int32Array
    val f32: Float32Array

    /** Fallback for unaligned or 8 byte access, created on first use. */
    val view: DataView

    class View(
        override val buffer: ArrayBuffer,
        override val byteOffset: Int = 0,
        override val byteLength: Int = buffer.byteLength,
    ) : MemorySegment {
        init {
            check(hostIsLittleEndian) { "MemorySegment requires a little endian host" }
            require(byteOffset and 3 == 0) { "Segment byteOffset must be 4 byte aligned, was $byteOffset" }
        }

        override val i8 = Int8Array(buffer, byteOffset, byteLength)
        override val i16 = Int16Array(buffer, byteOffset, byteLength ushr 1)
        override val i32 = Int32Array(buffer, byteOffset, byteLength ushr 2)
        override val f32 = Float32Array(buffer, byteOffset, byteLength ushr 2)

        private var _view: DataView? = null
        override val view: DataView
            get() = _view ?: DataView(buffer, byteOffset, byteLength).also { _view = it }
    }
}

private val hostIsLittleEndian = Int8Array(Int32Array(arrayOf(1)).buffer)[0] == 1.toByte()

// Typed arrays silently ignore out of bounds writes and misaligned offsets would round down,
// so check like the JVM MemorySegment does rather than corrupting data quietly.
@Suppress("NOTHING_TO_INLINE")
private inline fun MemorySegment.checkAccess(byteOffset: Int, size: Int) {
    if (byteOffset < 0 || byteOffset > byteLength - size || byteOffset and (size - 1) != 0)
        throw IndexOutOfBoundsException("Invalid $size byte access at offset $byteOffset for segment of $byteLength bytes")
}

actual fun MemorySegment.getByte(byteOffset: Int): Byte {
    checkAccess(byteOffset, 1)
    return i8[byteOffset]
}

actual fun MemorySegment.getShort(byteOffset: Int): Short {
    checkAccess(byteOffset, 2)
    return i16[byteOffset ushr 1]
}

actual fun MemorySegment.getInt(byteOffset: Int): Int {
    checkAccess(byteOffset, 4)
    return i32[byteOffset ushr 2]
}

actual fun MemorySegment.getFloat(byteOffset: Int): Float {
    checkAccess(byteOffset, 4)
    return f32[byteOffset ushr 2]
}

actual fun MemorySegment.getDouble(byteOffset: Int): Double {
    return view.getFloat64(byteOffset, littleEndian = true)
}

actual fun MemorySegment.setByte(byteOffset: Int, value: Byte) {
    checkAccess(byteOffset, 1)
    i8[byteOffset] = value
}

actual fun MemorySegment.setShort(byteOffset: Int, value: Short) {
    checkAccess(byteOffset, 2)
    i16[byteOffset ushr 1] = value
}

actual fun MemorySegment.setInt(byteOffset: Int, value: Int) {
    checkAccess(byteOffset, 4)
    i32[byteOffset ushr 2] = value
}

actual fun MemorySegment.setFloat(byteOffset: Int, value: Float) {
    checkAccess(byteOffset, 4)
    f32[byteOffset ushr 2] = value
}

actual fun MemorySegment.setDouble(byteOffset: Int, value: Double) {
    view.setFloat64(byteOffset, value, littleEndian = true)
}

/** Allocates new typed array views, avoid in hot paths. */
actual fun MemorySegment.slice(
    offset: Int,
    newSize: Int,
): MemorySegment {
    if (offset < 0 || newSize < 0 || offset > byteLength - newSize)
        throw IndexOutOfBoundsException("Slice [$offset, ${offset + newSize}) out of bounds for segment of $byteLength bytes")
    return MemorySegment.View(buffer, byteOffset + offset, newSize)
}

actual fun MemorySegment.copy(
    srcOffset: Long,
    destination: MemorySegment,
    dstOffset: Long,
    bytes: Long,
) {
    val start = srcOffset.toInt()
    val end = start + bytes.toInt()
    // subarray clamps silently, set already throws if the destination is too small
    if (start !in 0..end || end > byteLength)
        throw IndexOutOfBoundsException("Copy [$start, $end) out of bounds for segment of $byteLength bytes")
    destination.i8.set(i8.subarray(start, end), dstOffset.toInt())
}

actual val MemorySegment.byteSize: ULong get() = byteLength.toULong()
actual fun memorySegmentOf(length: Int): MemorySegment {
    return MemorySegment.View(ArrayBuffer(length))
}
