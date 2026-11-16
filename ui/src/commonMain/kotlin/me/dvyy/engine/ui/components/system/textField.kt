package me.dvyy.engine.ui.components.system

import androidx.compose.ui.unit.IntOffset
import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.components.foundation.scrollable
import me.dvyy.engine.ui.components.foundation.surface
import me.dvyy.engine.ui.components.foundation.text
import me.dvyy.engine.ui.interaction.clicked
import me.dvyy.engine.ui.interaction.focused
import me.dvyy.engine.ui.interaction.hovered
import me.dvyy.engine.ui.interaction.onTyped
import me.dvyy.engine.ui.layout.Fill
import me.dvyy.engine.ui.layout.Length
import me.dvyy.engine.ui.layout.Wrap
import me.dvyy.engine.ui.layout.dp

object FocusedTextFieldState {
    var scroll = 0
}


inline fun GUI.textField(text: String, crossinline onTextChanged: (String) -> Unit) = inputSurface {
    val source = interactions.source()
    if (source.clicked) {
        source.focused = true
        FocusedTextFieldState.scroll = 0
    }
    source.onTyped {
        FocusedTextFieldState.scroll += 10
        onTextChanged(text + it)
    }
    val offset = if (source.focused) FocusedTextFieldState.scroll else -1
    scrollable(IntOffset(-offset, 0), vertical = false) {
        text(text)
        textCursor()
    }
}

fun GUI.textCursor() {
    surface(theme.primary, width = 2.dp, height = Fill.atMost(32.dp)) {}
}

inline fun GUI.inputSurface(
    width: Length = Wrap,
    height: Length = Wrap,
    crossinline block: () -> Unit,
) {
    val peek = interactions.peek()
    val borderColor = when {
        peek.focused -> theme.primary
        peek.hovered -> theme.outline
        else -> theme.outlineVariant
    }
    surface(theme.surface, width, height, borderColor = borderColor, borderPx = 2f, padding = 4) {
        withContentColor(theme.onSurface) {
            block()
        }
    }
}