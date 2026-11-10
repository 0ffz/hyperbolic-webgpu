import io.ygdrasil.webgpu.ArrayBuffer
import me.dvyy.memorysegment.MemorySegment

actual fun ArrayBuffer.asMemorySegment(): MemorySegment = MemorySegment.View(this)

/** Returns the backing buffer directly when the segment spans all of it, otherwise copies the segment's bytes. */
actual fun MemorySegment.asArrayBuffer(): ArrayBuffer =
    if (byteOffset == 0 && byteLength == buffer.byteLength) buffer
    else buffer.slice(byteOffset, byteOffset + byteLength)
