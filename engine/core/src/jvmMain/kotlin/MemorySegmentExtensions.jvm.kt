import io.ygdrasil.webgpu.ArrayBuffer
import java.lang.foreign.MemorySegment

actual fun ArrayBuffer.asMemorySegment(): MemorySegment =
    MemorySegment.ofAddress(rawPointer.toLong()).reinterpret(size.toLong())

actual fun me.dvyy.memorysegment.MemorySegment.asArrayBuffer(): ArrayBuffer {
    return ArrayBuffer(address().toULong(), byteSize().toULong())
}