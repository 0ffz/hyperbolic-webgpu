import ffi.LibraryLoader
import io.ygdrasil.webgpu.glfwContextRenderer
import kotlinx.coroutines.runBlocking
import me.dvyy.engine.core.*
import me.dvyy.engine.core.resources.Size
import me.dvyy.engine.math.Px
import me.dvyy.engine.math.Vec2
import me.dvyy.hyperbolic.hyperbolicGeometryScene
import org.lwjgl.glfw.GLFW.*

const val TARGET_FPS = 165
const val FRAME_INTERVAL_NS = 1_000_000_000L / TARGET_FPS
const val IDLE_POLL_SECONDS = 0.1

/**
 * LWJGL's GLFW tries X11 before Wayland, so in a Wayland session (where XWayland also sets DISPLAY) it ends up on XWayland,
 * which costs extra copies and syncs per present. Asks for native Wayland instead when the session has it.
 * Must run before `glfwInit` (called in `glfwContextRenderer`). Set `HYPERBOLIC_X11=1` to compare against XWayland.
 */
private fun preferWayland() {
    if (System.getenv("HYPERBOLIC_X11") != null) return
    if (System.getenv("WAYLAND_DISPLAY") == null || !glfwPlatformSupported(GLFW_PLATFORM_WAYLAND)) return
    glfwInitHint(GLFW_PLATFORM, GLFW_PLATFORM_WAYLAND)
}

fun main() {
    runBlocking {
        LibraryLoader.load()
        initLog()
        preferWayland()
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
                val keyName = glfwGetKeyName(key, scancode)
                val mapped = if (keyName != null && keyName.length == 1) Key.of(keyName[0]) else when (key) {
                    GLFW_KEY_ESCAPE -> Key.Escape
                    GLFW_KEY_ENTER -> Key.Enter
                    GLFW_KEY_TAB -> Key.Tab
                    GLFW_KEY_BACKSPACE -> Key.Backspace
                    GLFW_KEY_DELETE -> Key.Delete
                    GLFW_KEY_LEFT -> Key.Left
                    GLFW_KEY_RIGHT -> Key.Right
                    GLFW_KEY_UP -> Key.Up
                    GLFW_KEY_DOWN -> Key.Down
                    GLFW_KEY_HOME -> Key.Home
                    GLFW_KEY_END -> Key.End
                    else -> return
                }
                var modifiers = Modifiers.None
                if (mods and GLFW_MOD_CONTROL != 0) modifiers = modifiers or Modifiers.Ctrl
                if (mods and GLFW_MOD_SHIFT != 0) modifiers = modifiers or Modifiers.Shift
                if (mods and GLFW_MOD_ALT != 0) modifiers = modifiers or Modifiers.Alt
                if (mods and GLFW_MOD_SUPER != 0) modifiers = modifiers or Modifiers.Meta
                receiveKeyPress(mapped, modifiers)
            }
        }

        val engine = Engine(glfwContext.wgpuContext, glfwInputState)

        engine.resizeWindow(Size.Fixed(glfwContext.wgpuContext.renderingContext.width.toInt(), glfwContext.wgpuContext.renderingContext.height.toInt()))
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
            engine.resizeWindow(Size.Fixed(wgpuContext.renderingContext.width.toInt(), wgpuContext.renderingContext.height.toInt()))
        }

        // The window's contents were damaged (e.g. uncovered on X11) and need drawing again
        glfwSetWindowRefreshCallback(glfwContext.windowHandler) { _ -> engine.requestRedraw() }

        engine.scene(Scene::hyperbolicGeometryScene)

        // Render every frame even without input, for profiling (e.g. RGP captures need frames being presented)
        val continuous = System.getenv("HYPERBOLIC_CONTINUOUS") != null
        var nextFrame = System.nanoTime()
        while (!glfwWindowShouldClose(glfwContext.windowHandler)) {
            if (continuous) engine.requestRedraw()
            // Sleep until an input event arrives or the next frame is due, instead of spinning on glfwPollEvents.
            // With nothing to redraw, sleep until the next event (the timeout catches tasks dispatched from other threads)
            val remaining = nextFrame - System.nanoTime()
            if (!engine.needsRedraw) glfwWaitEventsTimeout(IDLE_POLL_SECONDS)
            else if (remaining > 0) glfwWaitEventsTimeout(remaining / 1e9) else glfwPollEvents()
            engine.processEvents()
            val now = System.nanoTime()
            if (now >= nextFrame && engine.needsRedraw) {
                engine.update(System.currentTimeMillis())
                // Skip missed frames rather than rendering a burst to catch up after a stall
                nextFrame = maxOf(nextFrame + FRAME_INTERVAL_NS, now)
            }
        }
        glfwContext.close()
    }
}