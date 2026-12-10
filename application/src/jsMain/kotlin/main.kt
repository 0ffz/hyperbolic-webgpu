import io.ygdrasil.webgpu.canvasContextRenderer
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import me.dvyy.engine.core.*
import me.dvyy.engine.core.resources.Size
import me.dvyy.engine.math.Px
import me.dvyy.engine.math.Vec2
import me.dvyy.hyperbolic.hyperbolicGeometryScene
import org.w3c.dom.HTMLCanvasElement
import org.w3c.dom.events.KeyboardEvent
import org.w3c.dom.events.MouseEvent
import org.w3c.dom.events.WheelEvent
import org.w3c.dom.pointerevents.PointerEvent
import kotlin.math.roundToInt

/**
 * Browser counterpart of the GLFW input in `jvmMain/main.kt`, fed from DOM events on the canvas/window.
 *
 * Positions are in device pixels (CSS pixels * devicePixelRatio) so they match the canvas' backing size, the same way
 * GLFW cursor positions match the framebuffer when there's no content scaling.
 */
private class DomInputState(private val canvas: HTMLCanvasElement) : InputState() {
    private val dpr get() = window.devicePixelRatio
    private val pointerLocked get() = document.asDynamic().pointerLockElement == canvas

    /** Where the cursor was when [captureCursor] locked it, restored when unlocking (the OS cursor reappears there). */
    private var lockedAt: Vec2<Px>? = null

    fun onMouseMove(e: MouseEvent) {
        // While locked clientX/Y freeze, so integrate the relative movement into a virtual position like GLFW_CURSOR_DISABLED does
        val newPos = if (pointerLocked) cursorPos + Vec2((e.asDynamic().movementX as Double) * dpr, (e.asDynamic().movementY as Double) * dpr)
        else canvasPos(e)
        cursorDelta = newPos - cursorPos
        cursorPos = newPos
        receiveEvent(InputEvent.MOUSE_MOVE)
    }

    fun onMouseButton(e: MouseEvent, pressed: Boolean) {
        if (!pointerLocked) cursorPos = canvasPos(e) // A click can come without a preceding move (e.g. after focusing the tab)
        // DOM buttons: 0 left, 1 middle, 2 right (GLFW: left, right, middle)
        when (e.button.toInt()) {
            0 -> isLeftClick = pressed
            1 -> isMiddleClick = pressed
            2 -> isRightClick = pressed
        }
        receiveEvent(InputEvent.MOUSE_BUTTON)
    }

    fun onWheel(e: WheelEvent) {
        // GLFW reports ~1 per wheel notch with +y = up, the DOM reports pixels/lines/pages with +y = down
        val scale = when (e.deltaMode) {
            WheelEvent.DOM_DELTA_PIXEL -> 1.0 / 100.0
            WheelEvent.DOM_DELTA_LINE -> 1.0 / 3.0
            else -> 1.0
        }
        cursorScroll = Vec2(-e.deltaX * scale, -e.deltaY * scale)
        receiveEvent(InputEvent.SCROLL)
    }

    /**
     * Touch/pen input, treated as a left mouse button: pressing jumps the cursor to the touch point without a move
     * delta, so a drag only moves things by how far the finger travels afterwards.
     * Only the primary pointer (the first finger down) is tracked, later fingers are ignored.
     */
    fun onTouchDown(e: PointerEvent) {
        if (!e.isPrimary) return
        cursorPos = canvasPos(e)
        isLeftClick = true
        receiveEvent(InputEvent.MOUSE_BUTTON)
    }

    fun onTouchMove(e: PointerEvent) {
        if (!e.isPrimary) return
        onMouseMove(e)
    }

    /** Also used for `pointercancel` (e.g. the OS takes over the gesture), which never gets a matching `pointerup`. */
    fun onTouchUp(e: PointerEvent) {
        if (!e.isPrimary) return
        cursorPos = canvasPos(e)
        isLeftClick = false
        receiveEvent(InputEvent.MOUSE_BUTTON)
    }

    /** Returns whether the browser's default action should be suppressed. */
    fun onKeyDown(e: KeyboardEvent): Boolean {
        if (e.isComposing) return false // Let IMEs finish, their result is ignored for now (no composition events handled)
        var modifiers = Modifiers.None
        if (e.ctrlKey) modifiers = modifiers or Modifiers.Ctrl
        if (e.shiftKey) modifiers = modifiers or Modifiers.Shift
        if (e.altKey) modifiers = modifiers or Modifiers.Alt
        if (e.metaKey) modifiers = modifiers or Modifiers.Meta

        // `key` is the layout-aware character for printable keys ("a", "(", "é") or a name ("Enter", "Dead", "Shift")
        val key = e.key
        val codepoint = singleCodepoint(key)
        val mapped = if (codepoint != null) Key(lowercase(codepoint)) else when (key) {
            "Escape" -> Key.Escape
            "Enter" -> Key.Enter
            "Tab" -> Key.Tab
            "Backspace" -> Key.Backspace
            "Delete" -> Key.Delete
            "ArrowLeft" -> Key.Left
            "ArrowRight" -> Key.Right
            "ArrowUp" -> Key.Up
            "ArrowDown" -> Key.Down
            "Home" -> Key.Home
            "End" -> Key.End
            else -> return false // Modifiers alone, F-keys, dead keys...
        }
        receiveKeyPress(mapped, modifiers)
        // The DOM has no separate char event (keypress is deprecated), so typed text comes from the same keydown.
        // Like the GLFW char callback, Ctrl/Cmd combos are shortcuts rather than text.
        if (codepoint != null && !e.ctrlKey && !e.metaKey) receiveText(codepoint)

        // Keep browser shortcuts we don't use (Ctrl+R, Ctrl+Shift+I, F5...) working, but stop the ones we handle
        // from e.g. moving focus (Tab), scrolling (arrows, space) or opening dialogs (Ctrl+S, Ctrl+Z in some browsers)
        return mapped != Key.Escape
    }

    /** Releases all buttons, for when the page loses focus mid-press and will never see the mouseup. */
    fun releaseAll() {
        if (!isLeftClick && !isRightClick && !isMiddleClick) return
        isLeftClick = false
        isRightClick = false
        isMiddleClick = false
        receiveEvent(InputEvent.MOUSE_BUTTON)
    }

    override fun captureCursor(capture: Boolean) {
        if (capture) {
            if (pointerLocked) return
            lockedAt = cursorPos
            // Needs recent user activation, which the mouse press that started a drag provides. Newer browsers return
            // a Promise that rejects if refused, older ones fire `pointerlockerror`; either way, just stay unlocked
            val result = canvas.asDynamic().requestPointerLock()
            if (result != null && result != undefined) result.catch { _: dynamic -> }
        } else {
            if (pointerLocked) document.asDynamic().exitPointerLock()
            lockedAt?.let { cursorPos = it }
            lockedAt = null
        }
    }

    private fun canvasPos(e: MouseEvent): Vec2<Px> {
        val rect = canvas.getBoundingClientRect()
        return Vec2((e.clientX - rect.left) * dpr, (e.clientY - rect.top) * dpr)
    }
}

/** The codepoint of [s] if it's exactly one character (possibly a surrogate pair), otherwise null. */
private fun singleCodepoint(s: String): Int? = when {
    s.length == 1 -> s[0].code
    s.length == 2 && s[0].isHighSurrogate() && s[1].isLowSurrogate() ->
        0x10000 + ((s[0].code - 0xD800) shl 10) + (s[1].code - 0xDC00)
    else -> null
}

private fun lowercase(codepoint: Int) =
    if (codepoint <= 0xFFFF) codepoint.toChar().lowercaseChar().code else codepoint

fun main() {
    MainScope().launch {
        val canvasContext = canvasContextRenderer()
        val canvas = canvasContext.canvas.unsafeCast<HTMLCanvasElement>()
        canvas.tabIndex = 0 // Focusable, so keyboard events go to the app rather than the page
        canvas.focus()

        val input = DomInputState(canvas)
        val engine = Engine(canvasContext.wgpuContext, input)

        // Handle resizing: the canvas' CSS size follows the window, its backing store has to be resized by hand
        fun resizeCanvas() {
            val dpr = window.devicePixelRatio
            val width = (canvas.clientWidth * dpr).roundToInt()
            val height = (canvas.clientHeight * dpr).roundToInt()
            if (width <= 0 || height <= 0) return
            if (canvas.width != width || canvas.height != height) {
                canvas.width = width
                canvas.height = height
            }
            engine.resizeWindow(Size.Fixed(width, height))
        }
        resizeCanvas()
        // Also fires when the browser zoom (and so devicePixelRatio) changes
        window.addEventListener("resize", { resizeCanvas() })

        // Handle inputs. Moves/releases go on window so drags keep tracking outside the canvas, like GLFW does
        canvas.addEventListener("mousedown", { e ->
            canvas.focus()
            e.preventDefault() // No text selection / middle-click autoscroll
            input.onMouseButton(e as MouseEvent, pressed = true)
        })
        window.addEventListener("mouseup", { e -> input.onMouseButton(e as MouseEvent, pressed = false) })
        window.addEventListener("mousemove", { e -> input.onMouseMove(e as MouseEvent) })
        // Touch and pen go through pointer events: the emulated mouse events browsers send for them only cover taps
        // (mousedown/mouseup/click all at once when the finger lifts), never a drag. The mouse keeps the handlers above
        // since pointer events report a second button pressed during a drag as a move rather than a press.
        fun PointerEvent.isMouse() = pointerType == "mouse"
        canvas.addEventListener("pointerdown", { e ->
            val p = e as PointerEvent
            if (p.isMouse()) return@addEventListener
            canvas.focus()
            p.preventDefault() // Stops the emulated mouse events, which would press a second time
            input.onTouchDown(p)
        })
        // A touch pointer is implicitly captured by the element it started on, so its moves keep arriving here
        // (and bubbling to window) after the finger leaves the canvas
        window.addEventListener("pointermove", { e -> (e as PointerEvent).let { if (!it.isMouse()) input.onTouchMove(it) } })
        window.addEventListener("pointerup", { e -> (e as PointerEvent).let { if (!it.isMouse()) input.onTouchUp(it) } })
        window.addEventListener("pointercancel", { e -> (e as PointerEvent).let { if (!it.isMouse()) input.onTouchUp(it) } })
        canvas.addEventListener("contextmenu", { e -> e.preventDefault() }) // Right-drag rotates
        // Non-passive so preventDefault can stop page scroll / Ctrl+wheel browser zoom
        canvas.addEventListener("wheel", { e ->
            e.preventDefault()
            input.onWheel(e as WheelEvent)
        }, js("({ passive: false })"))
        canvas.addEventListener("keydown", { e ->
            if (input.onKeyDown(e as KeyboardEvent)) e.preventDefault()
        })
        // Releasing a button while the window isn't focused never sends mouseup, don't leave it stuck down
        window.addEventListener("blur", {
            input.captureCursor(false)
            input.releaseAll()
        })

        engine.scene(Scene::hyperbolicGeometryScene)

        // requestAnimationFrame runs at the display's refresh rate and pauses in background tabs. Events are queued
        // by the browser between frames, so (unlike GLFW) there's no waiting on them ourselves
        fun frame(@Suppress("UNUSED_PARAMETER") time: Double) {
            engine.processEvents()
            engine.update(kotlin.js.Date.now().toLong())
            window.requestAnimationFrame(::frame)
        }
        window.requestAnimationFrame(::frame)
    }
}
