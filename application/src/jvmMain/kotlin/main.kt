import ffi.LibraryLoader
import io.ygdrasil.webgpu.CompositeAlphaMode
import io.ygdrasil.webgpu.GPUTextureUsage
import io.ygdrasil.webgpu.SurfaceConfiguration
import io.ygdrasil.webgpu.glfwContextRenderer
import korlibs.math.geom.Vector2D
import korlibs.math.geom.Vector2I
import kotlinx.coroutines.runBlocking
import me.dvyy.engine.core.Engine
import me.dvyy.engine.InputEvent
import me.dvyy.engine.InputState
import me.dvyy.engine.core.Scene
import me.dvyy.hyperbolic.hyperbolicGeometryScene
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
        val glfwInputState = object : InputState() {
            fun onMouseButton(button: Int, action: Int) {
//                released = action == GLFW_RELEASE
//                started = action == GLFW_PRESS
                when (button) {
                    GLFW_MOUSE_BUTTON_LEFT -> isLeftClick = action != GLFW_RELEASE
                    GLFW_MOUSE_BUTTON_RIGHT -> isRightClick = action != GLFW_RELEASE
                    GLFW_MOUSE_BUTTON_MIDDLE -> isMiddleClick = action != GLFW_RELEASE
                }
                receiveEvent(InputEvent.MOUSE_BUTTON)
            }

            fun onMouseMove(x: Double, y: Double) {
                cursorPos = Vector2D(x, y)
                receiveEvent(InputEvent.MOUSE_MOVE)
            }
        }

        val engine = Engine(glfwContext.wgpuContext, glfwInputState)

        engine.resizeWindow(Vector2I(glfwContext.wgpuContext.renderingContext.width.toInt(), glfwContext.wgpuContext.renderingContext.height.toInt()))
        // Handle inputs
        glfwSetMouseButtonCallback(glfwContext.windowHandler) { _, button, action, modifiers -> glfwInputState.onMouseButton(button, action) }
        glfwSetCursorPosCallback(glfwContext.windowHandler) { _, x, y -> glfwInputState.onMouseMove(x, y) }
        glfwShowWindow(glfwContext.windowHandler)

        // Handle resizing
        glfwSetWindowAttrib(glfwContext.windowHandler, GLFW_RESIZABLE, GLFW_TRUE)
        glfwSetFramebufferSizeCallback(glfwContext.windowHandler) { window, width, height ->
            if (width <= 0 || height <= 0) return@glfwSetFramebufferSizeCallback // Ignore minimization
            val wgpuContext = glfwContext.wgpuContext
//            wgpuContext.surface.configure(
//                SurfaceConfiguration(
//                    device = wgpuContext.device,
//                    format = wgpuContext.renderingContext.textureFormat,
//                    usage = setOf(GPUTextureUsage.RenderAttachment),
//                    alphaMode = CompositeAlphaMode.Opaque
//                )
//            )
            engine.resizeWindow(Vector2I(wgpuContext.renderingContext.width.toInt(), wgpuContext.renderingContext.height.toInt()))
        }

        var lastGameTick = System.currentTimeMillis()
        engine.scene(Scene::hyperbolicGeometryScene)

        while (!glfwWindowShouldClose(glfwContext.windowHandler)) {
            glfwPollEvents()
            engine.processEvents()
            val diff = System.currentTimeMillis() - lastGameTick
            if (diff > UPDATE_INTERVAL) {
                engine.update(System.currentTimeMillis())
                lastGameTick = System.currentTimeMillis()
            }
        }
        glfwContext.close()
    }
}