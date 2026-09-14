import io.ygdrasil.webgpu.ArrayBuffer
import me.dvyy.memorysegment.MemorySegment
import org.khronos.webgl.DataView

actual fun ArrayBuffer.asMemorySegment(): MemorySegment = MemorySegment.View(DataView(this))