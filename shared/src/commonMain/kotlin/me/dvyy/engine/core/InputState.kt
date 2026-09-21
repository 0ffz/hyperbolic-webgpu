package me.dvyy.engine

import korlibs.math.geom.Vector2D

abstract class InputState {
    var cursorPos: Vector2D = Vector2D.ZERO
        protected set
    var isLeftClick: Boolean = false
        protected set
    var isRightClick: Boolean = false
        protected set
    var isMiddleClick: Boolean = false
        protected set

    val events = mutableListOf<InputEvent>()

    fun receiveEvent(inputEvent: InputEvent) {
        events += inputEvent
    }
}

enum class InputEvent {
    MOUSE_MOVE,
    MOUSE_BUTTON,
}