import ffi.LibraryLoader
import io.ygdrasil.webgpu.CompositeAlphaMode
import io.ygdrasil.webgpu.GPUTextureUsage
import io.ygdrasil.webgpu.SurfaceConfiguration
import io.ygdrasil.webgpu.autoClosableContext
import io.ygdrasil.webgpu.glfwContextRenderer
import kotlinx.atomicfu.atomic
import kotlinx.coroutines.runBlocking
import org.lwjgl.glfw.GLFW.*

// ~60 Frame per second
val UPDATE_INTERVAL = (1000.0 / 60.0).toInt()

fun main() {
    runBlocking {
        LibraryLoader.load()
        initLog()
        val glfwContext = glfwContextRenderer(
            width = 800,
            height = 800,
            title = "Hyperbolic plane"
        )

        autoClosableContext {
            val scene = createScene(glfwContext.wgpuContext)
            // Handle resizing
            glfwSetWindowAttrib(glfwContext.windowHandler, GLFW_RESIZABLE, GLFW_TRUE)
            glfwSetFramebufferSizeCallback(glfwContext.windowHandler) { window, width, height ->
                if (width <= 0 || height <= 0) return@glfwSetFramebufferSizeCallback // Ignore minimization
                val wgpuContext = glfwContext.wgpuContext
                wgpuContext.surface.configure(
                    SurfaceConfiguration(
                        device = wgpuContext.device,
                        format = wgpuContext.renderingContext.textureFormat,
                        usage = setOf(GPUTextureUsage.RenderAttachment),
                        alphaMode = CompositeAlphaMode.Opaque
                    )
                )
                scene.resize(
                    wgpuContext.renderingContext.width,
                    wgpuContext.renderingContext.height
                )
            }
            glfwSetMouseButtonCallback(glfwContext.windowHandler) { window, button, action ,modifiers ->
                if(action == GLFW_PRESS) {
                    if(button == GLFW_MOUSE_BUTTON_LEFT) {
                        scene.leftClickPressed = true
                    }
                } else if(action == GLFW_RELEASE) {
                    if (button == GLFW_MOUSE_BUTTON_LEFT) {
                        scene.leftClickPressed = false

                    }
                }
            }
            glfwSetCursorPosCallback(glfwContext.windowHandler) { window, x, y ->
                scene.onCursorMove(x, y)
            }
            glfwShowWindow(glfwContext.windowHandler)

            var lastGameTick = System.currentTimeMillis()

            while (!glfwWindowShouldClose(glfwContext.windowHandler)) {
                glfwPollEvents()
                val diff = System.currentTimeMillis() - lastGameTick
                if (diff > UPDATE_INTERVAL) {
                    lastGameTick = System.currentTimeMillis()
                    autoClosableContext {
                        with(scene) { render() }
                        glfwContext.wgpuContext.surface.present()
                        scene.frame += 1
                    }
                }
            }
        }
        glfwContext.close()
    }
}