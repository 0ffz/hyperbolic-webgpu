import korlibs.memory.buildByteArray
import org.khronos.webgl.ArrayBuffer
import org.khronos.webgl.DataView
import org.khronos.webgl.Float32Array
import kotlin.test.Test

fun ArrayBuffer.setFloat() {
    DataView(this).setFloat32(0, 1f)
}

class ArrayTests {
    @Test
    fun test() {
        println(ArrayBuffer(10).slice(1, 6).apply { setFloat() }.toByteArray().toList())
    }
    fun ArrayBuffer.toByteArray() = DataView(this).let { view ->
        buildByteArray {
            repeat(view.byteLength) {
                append(view.getUint8(it))
            }
        }
    }
}