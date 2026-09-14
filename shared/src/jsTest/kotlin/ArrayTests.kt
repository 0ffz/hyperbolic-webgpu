import korlibs.memory.buildByteArray
import me.dvyy.memorysegment.MemorySegment
import me.dvyy.memorysegment.setFloat
import me.dvyy.memorysegment.slice
import org.khronos.webgl.ArrayBuffer
import org.khronos.webgl.DataView
import org.khronos.webgl.Float32Array
import kotlin.test.Test


class ArrayTests {
    fun MemorySegment(length: Int) = MemorySegment.View(DataView(ArrayBuffer(length)))

    @Test
    fun test() {
        println(TriangleVertex(MemorySegment(28)).apply {
            position.apply {
                x = 1f
                y = 2f
                z = 3f
            }
            uv.x = 1f
            uv.y = 1f
            planesIndex = 123
        }.segment.view.buffer.toByteArray().toList())
    }
    fun ArrayBuffer.toByteArray() = DataView(this).let { view ->
        buildByteArray {
            repeat(view.byteLength) {
                append(view.getUint8(it))
            }
        }
    }
}