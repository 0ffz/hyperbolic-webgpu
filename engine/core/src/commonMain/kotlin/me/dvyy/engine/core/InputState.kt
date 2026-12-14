package me.dvyy.engine.core

import androidx.collection.MutableObjectList
import me.dvyy.engine.math.Px
import me.dvyy.engine.math.Vec2

abstract class InputState {
    var cursorPos: Vec2<Px> = Vec2()
        protected set(value) {
            field = value
            hasCursorPos = true
        }

    /** False until the platform reports a cursor position, before that [cursorPos] is a placeholder (0, 0). */
    var hasCursorPos: Boolean = false
        private set

    /** Movement of the latest move event. Several can arrive per frame, per-frame code wants [frameCursorDelta]. */
    var cursorDelta: Vec2<Px> = Vec2()
        protected set(value) {
            field = value
            frameCursorDelta += value
        }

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

    /** Total cursor movement since the last frame. */
    var frameCursorDelta: Vec2<Px> = Vec2()
        private set

    /** Total wheel movement since the last frame. */
    var frameScroll: Vec2<Px> = Vec2()
        private set

    /** Key presses (including held-key repeats) and typed text since the last frame, in the order they happened. */
    val keyboardEvents = KeyboardEvents()

    val events = MutableObjectList<InputEvent>()

    /**
     * Hides and locks the cursor while true, so [cursorPos] keeps changing past the window edges (e.g. while
     * dragging a number field). The cursor reappears where it was when captured. No-op on platforms without support.
     */
    open fun captureCursor(capture: Boolean) {}

    fun receiveEvent(inputEvent: InputEvent) {
        events += inputEvent
    }

    fun receiveKeyPress(key: Key, modifiers: Modifiers = Modifiers.None) {
        keyboardEvents.add(KeyboardEvent.keyPress(key, modifiers))
    }

    /**
     * Adds a typed Unicode [codepoint] (as a character rather than a key, so Shift+9 is "(" on a US layout),
     * ignoring control characters.
     */
    fun receiveText(codepoint: Int) {
        if (codepoint < 0x20 || codepoint == 0x7F) return
        keyboardEvents.add(KeyboardEvent.text(codepoint))
    }

    /** Clears what was accumulated since the last frame, called by [Engine.update] after the frame's update. */
    fun endFrame() {
        leftPressPos = null
        frameScroll = Vec2()
        frameCursorDelta = Vec2()
        keyboardEvents.clear()
    }
}

enum class InputEvent {
    MOUSE_MOVE,
    MOUSE_BUTTON,
    SCROLL,
}