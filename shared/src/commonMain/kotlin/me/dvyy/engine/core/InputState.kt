package me.dvyy.engine.core

import androidx.collection.MutableObjectList
import korlibs.math.geom.Vector2F

abstract class InputState {
    var cursorPos: Vector2F = Vector2F.ZERO
        protected set
    var cursorDelta: Vector2F = Vector2F.ZERO
        protected set
    var cursorScroll: Vector2F = Vector2F.ZERO
    var isLeftClick: Boolean = false
        protected set
    var isRightClick: Boolean = false
        protected set
    var isMiddleClick: Boolean = false
        protected set

    //    var released: Boolean = true
//        protected set
//    var started: Boolean = true
//        protected set
    val events = MutableObjectList<InputEvent>()

    /** Key presses (including held-key repeats) since the last [Engine.processEvents]. */
    val keyPresses = MutableObjectList<KeyPress>()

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