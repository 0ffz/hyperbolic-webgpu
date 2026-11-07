import ffi.LibraryLoader
import io.ygdrasil.webgpu.glfwContextRenderer
import korlibs.math.geom.Vector2D
import korlibs.math.geom.Vector2I
import korlibs.math.geom.toFloat
import korlibs.math.geom.vec
import korlibs.math.geom.vec2
import kotlinx.coroutines.runBlocking
import me.dvyy.engine.core.*
import me.dvyy.hyperbolic.hyperbolicGeometryScene
import me.dvyy.hyperbolic.model.geometry.Px
import me.dvyy.hyperbolic.model.geometry.Vec2
import org.lwjgl.glfw.GLFW.*

// ~60 Frame per second
val UPDATE_INTERVAL = (1000.0 / 165.0).toInt()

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

            override fun captureCursor(capture: Boolean) {
                glfwSetInputMode(
                    glfwContext.windowHandler, GLFW_CURSOR,
                    if (capture) GLFW_CURSOR_DISABLED else GLFW_CURSOR_NORMAL,
                )
            }

            fun onScroll(xOffset: Double, yOffset: Double) {
                cursorScroll = Vec2(xOffset.toFloat(), yOffset.toFloat())
                receiveEvent(InputEvent.SCROLL)
            }

            fun onMouseMove(x: Double, y: Double) {
                cursorDelta = Vec2<Px>(x, y) - cursorPos
                cursorPos = Vec2(x, y)
                receiveEvent(InputEvent.MOUSE_MOVE)
            }

            fun onKey(key: Int, scancode: Int, action: Int, mods: Int) {
                if (action == GLFW_RELEASE) return
                val name = glfwGetKeyName(key, scancode) ?: when (key) {
                    GLFW_KEY_ESCAPE -> "Escape"
                    GLFW_KEY_ENTER -> "Enter"
                    GLFW_KEY_TAB -> "Tab"
                    GLFW_KEY_BACKSPACE -> "Backspace"
                    GLFW_KEY_DELETE -> "Delete"
                    GLFW_KEY_LEFT -> "ArrowLeft"
                    GLFW_KEY_RIGHT -> "ArrowRight"
                    GLFW_KEY_UP -> "ArrowUp"
                    GLFW_KEY_DOWN -> "ArrowDown"
                    GLFW_KEY_HOME -> "Home"
                    GLFW_KEY_END -> "End"
                    else -> return
                }
                receiveKeyPress(
                    KeyPress(
                        name,
                        ctrl = mods and GLFW_MOD_CONTROL != 0,
                        shift = mods and GLFW_MOD_SHIFT != 0,
                        alt = mods and GLFW_MOD_ALT != 0,
                        meta = mods and GLFW_MOD_SUPER != 0,
                    )
                )
            }
        }

        val engine = Engine(glfwContext.wgpuContext, glfwInputState)

        engine.resizeWindow(Vector2I(glfwContext.wgpuContext.renderingContext.width.toInt(), glfwContext.wgpuContext.renderingContext.height.toInt()))
        // Handle inputs
        glfwSetMouseButtonCallback(glfwContext.windowHandler) { _, button, action, modifiers -> glfwInputState.onMouseButton(button, action) }
        glfwSetCursorPosCallback(glfwContext.windowHandler) { _, x, y -> glfwInputState.onMouseMove(x, y) }
        glfwSetKeyCallback(glfwContext.windowHandler) { _, key, scancode, action, mods -> glfwInputState.onKey(key, scancode, action, mods) }
        glfwSetCharModsCallback(glfwContext.windowHandler) { _, codepoint, mods ->
            // Shortcuts like Ctrl+A aren't typed text
            if (mods and (GLFW_MOD_CONTROL or GLFW_MOD_SUPER) == 0) glfwInputState.receiveText(codepoint)
        }
        glfwSetScrollCallback(glfwContext.windowHandler) { _, x, y -> glfwInputState.onScroll(x, y) }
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