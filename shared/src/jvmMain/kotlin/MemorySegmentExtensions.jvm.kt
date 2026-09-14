import java.lang.foreign.MemorySegment

actual fun io.ygdrasil.webgpu.ArrayBuffer.asMemorySegment(): MemorySegment =
    MemorySegment.ofAddress(rawPointer.toLong()).reinterpret(size.toLong())