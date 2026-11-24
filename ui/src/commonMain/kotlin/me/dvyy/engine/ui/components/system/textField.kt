package me.dvyy.engine.ui.components.system

import androidx.compose.ui.unit.IntOffset
import me.dvyy.engine.core.Key
import me.dvyy.engine.core.insertCodepoint
import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.components.foundation.annotatedText
import me.dvyy.engine.ui.components.foundation.box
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
        // Only reset scroll when focusing a new field, clicking inside the focused one keeps its scroll
        if (!source.focused) FocusedTextFieldState.scroll = 0
        source.focused = true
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
        val offset = source.localClickPosition.x + FocusedTextFieldState.scroll
        FocusedTextFieldState.cursorLocation = TextHelpers.closestCharacter(offset.toFloat(), text, font, fontSize)
    }
    val focused = source.focused
    val cursorX = if (focused) TextHelpers.textWidth(text, font, fontSize, 0, FocusedTextFieldState.cursorLocation) else 0f
    scrollable(vertical = false, width, height, offset = { viewport, content ->
        if (!focused) return@scrollable IntOffset.Zero
        // scroll to always keep cursor on screen
        val cursorLeft = cursorX.toInt() - CURSOR_HALF_WIDTH
        val cursorRight = cursorX.toInt() + CURSOR_HALF_WIDTH
        val maxScroll = (content.width + CURSOR_HALF_WIDTH - viewport.width).coerceAtLeast(0)
        val scroll = when {
            cursorRight - FocusedTextFieldState.scroll > viewport.width -> cursorRight - viewport.width
            cursorLeft - FocusedTextFieldState.scroll < 0 -> cursorLeft
            else -> FocusedTextFieldState.scroll
        }.coerceIn(0, maxScroll)
        FocusedTextFieldState.scroll = scroll
        IntOffset(-scroll, 0)
    }) {
        // TODO scrollable node currently only offsets its children so draw commands don't get offset correctly unless inside a box. In the future, try to do this automatically
        // At least 1dp wide so the box isn't culled as invisible when the text is empty
        box(width = Wrap.atLeast(1.dp)) {
            annotatedText(text)
            if (focused) drawOver {
                rect(theme.primary, anchors = Anchors(t = 0f, b = 1f, l = 0f, r = 0f), offsets = Offsets(l = cursorX - CURSOR_HALF_WIDTH, r = cursorX + CURSOR_HALF_WIDTH, t = 0f, b = 0f))
            }
        }
    }
}

@PublishedApi
internal const val CURSOR_HALF_WIDTH = 1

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