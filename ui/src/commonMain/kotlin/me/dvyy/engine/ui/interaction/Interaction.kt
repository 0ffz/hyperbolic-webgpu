package me.dvyy.engine.ui.interaction

import me.dvyy.engine.ui.GUI
import kotlin.jvm.JvmInline

@JvmInline
value class Interaction(val id: Long)

context(gui: GUI)
val Interaction.clicked: Boolean get() = gui.interactions.clickedId == id

context(gui: GUI)
val Interaction.hovered: Boolean get() = gui.interactions.hoveredId == id

context(gui: GUI)
var Interaction.focused: Boolean
    get() = gui.interactions.focusedId == id
    set(value) {
        if (value) gui.interactions.focusedId = id else if (gui.interactions.focusedId == id) gui.interactions.focusedId = -1
    }

context(gui: GUI)
val Interaction.typed: String? get() = if (!focused) null else gui.interactions.typed

context(gui: GUI)
inline fun Interaction.onTyped(block: (String) -> Unit) {
    val typed = typed
    if (!typed.isNullOrEmpty()) block(typed)
}