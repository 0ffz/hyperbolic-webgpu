package me.dvyy.engine.core

import androidx.collection.MutableObjectList
import korlibs.math.geom.Vector2F

abstract class InputState {
    var cursorPos: Vector2F = Vector2F.ZERO
        protected set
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

    /**
     * Hides and locks the cursor while true, so [cursorPos] keeps changing past the window edges (e.g. while
     * dragging a number field). The cursor reappears where it was when captured. No-op on platforms without support.
     */
    open fun captureCursor(capture: Boolean) {}

    fun receiveEvent(inputEvent: InputEvent) {
        events += inputEvent
    }
}

enum class InputEvent {
    MOUSE_MOVE,
    MOUSE_BUTTON,
}