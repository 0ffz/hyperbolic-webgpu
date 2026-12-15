package me.dvyy.engine.ui.interaction

import androidx.compose.ui.unit.IntOffset
import me.dvyy.engine.core.KeyboardEvent
import me.dvyy.engine.ui.GUI
import kotlin.jvm.JvmInline

@JvmInline
value class Interaction(val id: Long) {
    context(gui: GUI)
    val clicked: Boolean get() = gui.interactions.clickedId == id

    context(gui: GUI)
    val dragged: Boolean get() = gui.interactions.draggedId == id

    /** The left button was let go over this node (wherever it was pressed), e.g. to pick a menu item after dragging onto it. */
    context(gui: GUI)
    val released: Boolean get() = gui.interactions.releasedId == id

    context(gui: GUI)
    val hovered: Boolean get() = gui.interactions.hoveredId == id

    context(gui: GUI)
    var focused: Boolean
        get() = gui.interactions.focusedId == id
        set(value) {
            if (value) gui.interactions.focusedId = id else if (gui.interactions.focusedId == id) gui.interactions.focusedId = -1
        }

    context(gui: GUI)
    val localClickPosition: IntOffset get() = if (clicked || dragged) gui.interactions.localClickPosition else IntOffset(0, 0)

    /**
     * Runs [block] for each key press and typed character from last frame while this node was focused, in the
     * order they happened (so e.g. "b, Backspace, Left, c" within one frame applies correctly).
     */
    context(gui: GUI)
    inline fun onKeyboardEvent(block: (KeyboardEvent) -> Unit) {
        if (!focused) return
        gui.interactions.keyboardEvents.forEach(block)
    }
}