import io.ygdrasil.webgpu.AutoClosableContext
import io.ygdrasil.webgpu.HTMLCanvasElement
import io.ygdrasil.webgpu.asInt
import io.ygdrasil.webgpu.asJsNumber
import io.ygdrasil.webgpu.autoClosableContext
import io.ygdrasil.webgpu.canvasContextRenderer
import korlibs.memory.toInt64
import kotlinx.browser.window
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

external fun setInterval(render: () -> Unit, updateInterval: Int)

// ~60 Frame per second
val UPDATE_INTERVAL = (1000.0 / 60.0).toInt()

fun main() {
    MainScope().launch {
        val globalAutoClosableContext = AutoClosableContext()
        val canvas = canvasContextRenderer(width = null, height = null)

        val scene = globalAutoClosableContext.createScene(canvas.wgpuContext)

        // Handle resizing
        val domCanvas = canvas.canvas.unsafeCast<HTMLCanvasElement>()
        fun resizeCanvas() {
            val dpr = window.devicePixelRatio
            val newWidth = (domCanvas.clientWidth.asInt() * dpr).toInt()
            val newHeight = (domCanvas.clientHeight.asInt() * dpr).toInt()
            if (domCanvas.width.asInt() != newWidth || domCanvas.height.asInt() != newHeight) {
                domCanvas.width = newWidth.asJsNumber()
                domCanvas.height = newHeight.asJsNumber()
                scene.resize(newWidth.toUInt(), newHeight.toUInt())
            }
        }
        window.addEventListener("resize", { resizeCanvas() })

        setInterval({
            MainScope().launch {
                autoClosableContext {
                    with(scene) { render() }
                    scene.frame += 1
                }
            }
        }, UPDATE_INTERVAL)
    }
}