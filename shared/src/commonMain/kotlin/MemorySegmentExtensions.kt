import io.ygdrasil.webgpu.ArrayBuffer
import me.dvyy.memorysegment.MemorySegment

expect fun ArrayBuffer.asMemorySegment(): MemorySegment
expect fun MemorySegment.asArrayBuffer(): ArrayBuffer