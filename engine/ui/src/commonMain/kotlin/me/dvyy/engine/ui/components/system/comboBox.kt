package me.dvyy.engine.ui.components.system

import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.components.foundation.*
import me.dvyy.engine.ui.layout.Fill
import me.dvyy.engine.ui.layout.Length
import me.dvyy.engine.ui.layout.Wrap
import me.dvyy.engine.ui.layout.dp
import me.dvyy.engine.ui.text.Lucide

fun GUI.comboBox(
    options: List<String>,
    selected: Int,
    onSelected: (Int) -> Unit,
    width: Length = Wrap,
    height: Length = Wrap,
) {
    //TODO hovering should affect border color, but we currently have no way of passing interaction out here
    inputSurface {
        val interaction = interactions.source()
        row(align = Align.Center) {
            text(options[selected])
            spacer(weight = 1f)
            button(onClick = { interaction.focused = !interaction.focused }, colors = theme.iconButton) { text("${Lucide.ChevronDown}") }
        }
        if (interaction.clicked) interaction.focused = !interaction.focused
        if (interaction.focused) popup {
            column {
                spacer(height = 4.dp)
                optionList(options, selected, onSelected = {
                    onSelected(it)
                    interaction.focused = false
                })
            }
        }
    }
}

fun GUI.surfacePopup(
    width: Length = Wrap,
    content: () -> Unit,
) {
    //TODO popup should be able to know parent's measured width once we implement multiple passes
    surface(
        width = width,
        color = theme.surfaceContainerLow,
        borderColor = theme.outlineVariant,
        borderPx = 1.5f,
        padding = 4.dp
    ) {
        blockPointer(clearFocus = false)
        content()
    }
}

/**
 * A column of [options] as buttons, highlighting the one at [selected], as shown in a [comboBox]'s dropdown or a
 * text field's suggestions. Clicking an option calls [onSelected] with its index.
 */
fun GUI.optionList(
    options: List<String>,
    selected: Int,
    onSelected: (Int) -> Unit,
    width: Length = Wrap,
) {
    //TODO popup should be able to know parent's measured width once we implement multiple passes
    surfacePopup(width) {
        withContentColor(theme.onSurface) {
            column(gap = 4.dp) {
                options.forEachIndexed { index, string ->
                    val colors = if (index == selected) theme.primarySurfaceButton else theme.iconButton
                    button(width = Fill, colors = colors, onClick = { onSelected(index) }) { text(string) }
                }
            }
        }
    }
}
