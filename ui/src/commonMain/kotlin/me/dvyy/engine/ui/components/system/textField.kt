package me.dvyy.engine.ui.components.system

import androidx.compose.ui.unit.IntOffset
import me.dvyy.engine.core.Key
import me.dvyy.engine.core.insertCodepoint
import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.components.foundation.annotatedText
import me.dvyy.engine.ui.components.foundation.column
import me.dvyy.engine.ui.components.foundation.scrollable
import me.dvyy.engine.ui.components.foundation.surface
import me.dvyy.engine.ui.layout.*
import me.dvyy.engine.ui.text.AnnotatedString
import me.dvyy.engine.ui.text.TextHelpers

object FocusedTextFieldState {
    var cursorLocation = 0
    var scroll = 0
}


inline fun GUI.basicTextField(
    text: AnnotatedString,
    width: Length = Wrap,
    height: Length = Wrap,
    crossinline onTextChanged: (String) -> Unit,
) = column {
    val source = interactions.source()
    if (source.clicked) {
        source.focused = true
        FocusedTextFieldState.scroll = 0
    }
    // Apply last frame's keys and text in order to a local copy, then report the result once
    if (source.focused) {
        val buffer = StringBuilder(text.text)
        var cursor = FocusedTextFieldState.cursorLocation.coerceIn(0, buffer.length)
        source.onKeyboardEvent { event ->
            if (event.isText) cursor += buffer.insertCodepoint(cursor, event.codepoint)
            else when (event.key) {
                Key.Left -> cursor = (cursor - 1).coerceAtLeast(0)
                Key.Right -> cursor = (cursor + 1).coerceAtMost(buffer.length)
                Key.Home -> cursor = 0
                Key.End -> cursor = buffer.length
                Key.Delete -> if (cursor < buffer.length) buffer.deleteAt(cursor)
                Key.Backspace -> if (cursor > 0) buffer.deleteAt(--cursor)
            }
        }
        FocusedTextFieldState.cursorLocation = cursor
        if (!buffer.contentEquals(text.text)) onTextChanged(buffer.toString())
    }
    // on click, move cursor to clicked area
    if (source.clicked) {
        // 4.dp comes from inputSurface's padding, TODO don't hardcode
        val offset = source.localClickPosition.x + FocusedTextFieldState.scroll
        FocusedTextFieldState.cursorLocation = TextHelpers.closestCharacter(offset.toFloat(), text, font, fontSize)
    }
    val offset = if (source.focused) FocusedTextFieldState.scroll else 0
    scrollable(IntOffset(-offset, 0), vertical = false, width, height) {
        annotatedText(text)
        if (source.focused) drawOver {
            val x = TextHelpers.textWidth(text, font, fontSize, 0, FocusedTextFieldState.cursorLocation)
            rect(theme.primary, anchors = Anchors(t = 0f, b = 1f, l = 0f, r = 0f), offsets = Offsets(l = x - 1, r = x + 1, t = 0f, b = 0f))
        }
    }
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
    surface(width, height, theme.surfaceContainerLow, borderColor = borderColor, borderPx = 2f, padding = 4.dp) {
        withContentColor(theme.onSurface) {
            block()
        }
    }
}