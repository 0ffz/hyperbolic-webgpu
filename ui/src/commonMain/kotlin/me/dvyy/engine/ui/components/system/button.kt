package me.dvyy.engine.ui.components.system

import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.components.foundation.surface
import me.dvyy.engine.ui.layout.*
import me.dvyy.engine.ui.theme.ButtonColors
import kotlin.math.roundToInt

inline fun GUI.button(
    crossinline onClick: () -> Unit,
    width: Length = Wrap,
    height: Length = Wrap,
    colors: ButtonColors = theme.primaryButton,
    crossinline content: () -> Unit,
) {
    val color = colors.containerColor
    //TODO center surface using a box layout
    surface(width, height, color, colors.contentColor, padding = 4.dp) {
        val interaction = interactions.source()
        content()
        if (interaction.hovered) drawOver { rect(colors.contentColor.copy(a = 0.08), cornerRadius = 4f) }
        if (interaction.clicked) onClick()
    }
}

const val halfSliderWidth = 8f

inline fun GUI.intSlider(
    value: Int,
    crossinline onValueChange: (Int) -> Unit,
    width: Length = Wrap.atLeast(100.dp),
    height: Length = Wrap.atLeast(40.dp),
    min: Int = 0, max: Int = 100,
) {
    surface(width, height, theme.surfaceContainerLow, borderColor = theme.outlineVariant, borderPx = 1.5f) {
        val source = interactions.source()
        if (source.dragged) {
            //TODO add back when popup has a way of not being dismissed when children are focused
//            source.focused = true
            val percent = (source.localClickPosition.x.toFloat() / interactions.clickedNodeSize.width)
            onValueChange(min + (percent * (max - min)).roundToInt())
        }
        drawOver {
            val percentage = (value.toFloat() - min) / (max - min)
            rect(theme.secondaryContainer, anchors = Anchors(percentage, 0f, percentage, 1f), offsets = Offsets(-halfSliderWidth, 4f, halfSliderWidth, -4f), cornerRadius = 4f)
        }
    }
}