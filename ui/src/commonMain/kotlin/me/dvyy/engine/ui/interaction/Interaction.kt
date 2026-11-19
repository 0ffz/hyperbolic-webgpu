package me.dvyy.engine.ui.interaction

import me.dvyy.engine.core.KeyPress
import me.dvyy.engine.ui.GUI
import kotlin.jvm.JvmInline

@JvmInline
value class Interaction(val id: Long) {
    context(gui: GUI)
    val clicked: Boolean get() = gui.interactions.clickedId == id

    context(gui: GUI)
    val hovered: Boolean get() = gui.interactions.hoveredId == id

    context(gui: GUI)
    var focused: Boolean
        get() = gui.interactions.focusedId == id
        set(value) {
            if (value) gui.interactions.focusedId = id else if (gui.interactions.focusedId == id) gui.interactions.focusedId = -1
        }

    context(gui: GUI)
    val typed: String? get() = if (!focused) null else gui.interactions.typed

    context(gui: GUI)
    inline fun onTyped(block: (String) -> Unit) {
        val typed = typed
        if (!typed.isNullOrEmpty()) block(typed)
    }

    /** Runs [block] for each key pressed last frame while this node was focused, in the order they were pressed. */
    context(gui: GUI)
    inline fun onKeyPress(block: (KeyPress) -> Unit) {
        if (!focused) return
        gui.interactions.keyPresses.forEach(block)
    }
}