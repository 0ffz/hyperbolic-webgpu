package me.dvyy.engine.core

import androidx.collection.MutableObjectList
import korlibs.math.geom.Vector2F
import me.dvyy.engine.math.Px
import me.dvyy.engine.math.Vec2

abstract class InputState {
    var cursorPos: Vec2<Px> = Vec2()
        protected set
    var cursorDelta: Vec2<Px> = Vec2()
        protected set
    /** Wheel movement of the latest scroll event. */
    var cursorScroll: Vec2<Px> = Vec2()
        protected set(value) {
            field = value
            frameScroll += value
        }
    var isLeftClick: Boolean = false
        protected set(value) {
            if (value && !field) leftPressPos = cursorPos
            field = value
        }
    var isRightClick: Boolean = false
        protected set
    var isMiddleClick: Boolean = false
        protected set

    // ---- Accumulated since the last frame, cleared by endFrame() once the frame's update has read them ----

    /** Where the left button was last pressed since the last frame, null if it wasn't. */
    var leftPressPos: Vec2<Px>? = null
        private set

    /** Total wheel movement since the last frame. */
    var frameScroll: Vec2<Px> = Vec2()
        private set

    /** Key presses (including held-key repeats) since the last frame. */
    val keyPresses = MutableObjectList<KeyPress>()

    val events = MutableObjectList<InputEvent>()

    /**
     * Hides and locks the cursor while true, so [cursorPos] keeps changing past the window edges (e.g. while
     * dragging a number field). The cursor reappears where it was when captured. No-op on platforms without support.
     */
    open fun captureCursor(capture: Boolean) {}

    fun receiveEvent(inputEvent: InputEvent) {
        events += inputEvent
    }

    fun receiveKeyPress(press: KeyPress) {
        keyPresses += press
    }

    /**
     * Text typed since the last frame, as characters rather than keys (so Shift+9 is "(" on a US layout).
     * Read by whatever has keyboard focus.
     */
    val textInput = StringBuilder()

    /** Clears what was accumulated since the last frame, called by [Engine.update] after the frame's update. */
    fun endFrame() {
        leftPressPos = null
        frameScroll = Vec2()
        keyPresses.clear()
        textInput.clear()
    }

    /** Adds a typed Unicode [codepoint] to [textInput], ignoring control characters. */
    fun receiveText(codepoint: Int) {
        if (codepoint < 0x20 || codepoint == 0x7F) return
        if (codepoint <= 0xFFFF) textInput.append(codepoint.toChar())
        else {
            // Outside the BMP, as a UTF-16 surrogate pair
            val c = codepoint - 0x10000
            textInput.append((0xD800 + (c shr 10)).toChar()).append((0xDC00 + (c and 0x3FF)).toChar())
        }
    }
}

/**
 * A key press, with [key] named like the DOM's `KeyboardEvent.key`: the layout's lowercase character for printable
 * keys (so shortcuts follow the user's keyboard layout), or a name like "Escape" or "Delete" otherwise.
 */
data class KeyPress(
    val key: String,
    val ctrl: Boolean = false,
    val shift: Boolean = false,
    val alt: Boolean = false,
    val meta: Boolean = false,
) {
    /** Ctrl, or Cmd on macOS. */
    val primary get() = ctrl || meta
}

enum class InputEvent {
    MOUSE_MOVE,
    MOUSE_BUTTON,
    SCROLL,
}