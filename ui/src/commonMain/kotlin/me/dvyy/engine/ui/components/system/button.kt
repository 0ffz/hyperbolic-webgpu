package me.dvyy.engine.ui.components.system

import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.components.foundation.surface
import me.dvyy.engine.ui.interaction.clicked
import me.dvyy.engine.ui.interaction.hovered
import me.dvyy.engine.ui.layout.Length
import me.dvyy.engine.ui.layout.Wrap
import me.dvyy.engine.ui.theme.ButtonColors

inline fun GUI.button(
    crossinline onClick: () -> Unit,
    width: Length = Wrap,
    height: Length = Wrap,
    colors: ButtonColors = theme.primaryButton,
    crossinline content: () -> Unit,
) {
    val color = colors.containerColor
    //TODO center surface using a box layout
    surface(color, width, height, padding = 4) {
        val interaction = interactions.source()
        withContentColor(colors.contentColor) {
            content()
        }
        if (interaction.hovered) drawOver { rect(colors.contentColor.copy(a = 0.08), cornerRadius = 4f) }
        if (interaction.clicked) onClick()
    }
}