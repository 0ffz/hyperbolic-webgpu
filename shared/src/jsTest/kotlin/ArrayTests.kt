import io.ygdrasil.webgpu.writeInto
import korlibs.memory.buildByteArray
import me.dvyy.memorysegment.MemorySegment
import me.dvyy.memorysegment.copyTo
import me.dvyy.memorysegment.memorySegmentOf
import me.dvyy.memorysegment.setFloat
import me.dvyy.memorysegment.slice
import org.khronos.webgl.ArrayBuffer
import org.khronos.webgl.DataView
import org.khronos.webgl.Float32Array
import kotlin.test.Test
import kotlin.test.assertEquals


class ArrayTests {
    fun MemorySegment(length: Int) = MemorySegment.View(DataView(ArrayBuffer(length)))

    @Test
    fun test() {
        val dest = memorySegmentOf(28)
        val src = memorySegmentOf(28)
        println(TriangleVertex(src).apply {
            position.apply {
                x = 1f
                y = 2f
                z = 3f
            }
            uv.x = 1f
            uv.y = 1f
        }.segment.view.buffer.toByteArray().toList())
        src.copyTo(dest)
        println(dest.view.buffer.toByteArray().toList())
    }
    fun ArrayBuffer.toByteArray() = DataView(this).let { view ->
        buildByteArray {
            repeat(view.byteLength) {
                append(view.getUint8(it))
            }
        }
    }

    @Test
    fun `should layout bytes correctly`() {
        val dest = memorySegmentOf(24 * 3)
        val created = Cube.vertices.segment
        Cube.cubeVertexArray.writeInto(dest.view.buffer)
        assertEquals(
            created.view.buffer.toByteArray().toList(),
            dest.view.buffer.toByteArray().toList()
        )
    }
}