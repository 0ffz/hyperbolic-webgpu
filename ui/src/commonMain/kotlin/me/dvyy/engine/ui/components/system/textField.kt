package me.dvyy.engine.ui.components.system

import androidx.compose.ui.unit.IntOffset
import me.dvyy.engine.core.Key
import me.dvyy.engine.core.KeyboardEvent
import me.dvyy.engine.core.insertCodepoint
import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.components.foundation.*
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
            else when (TextEditAction.of(event)) {
                TextEditAction.Left -> cursor = (cursor - 1).coerceAtLeast(0)
                TextEditAction.Right -> cursor = (cursor + 1).coerceAtMost(buffer.length)
                TextEditAction.WordLeft -> cursor = TextEditAction.previousWordStart(buffer, cursor)
                TextEditAction.WordRight -> cursor = TextEditAction.nextWordEnd(buffer, cursor)
                TextEditAction.Home -> cursor = 0
                TextEditAction.End -> cursor = buffer.length
                TextEditAction.Delete -> if (cursor < buffer.length) buffer.deleteAt(cursor)
                TextEditAction.Backspace -> if (cursor > 0) buffer.deleteAt(--cursor)
                TextEditAction.BackspaceWord -> {
                    val start = TextEditAction.previousWordStart(buffer, cursor)
                    buffer.deleteRange(start, cursor)
                    cursor = start
                }

                null -> {}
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

/** Editing commands a text field understands, mapped from key presses with each platform's preferred shortcuts. */
enum class TextEditAction {
    Left, Right, WordLeft, WordRight, Home, End, Delete, Backspace, BackspaceWord;

    companion object {
        fun of(event: KeyboardEvent): TextEditAction? {
            // Word-wise is Ctrl on Windows/Linux and Option (Alt) on macOS. Without OS detection we accept either.
            // TODO macOS also uses Cmd+Left/Right for Home/End and Cmd+Backspace to delete to the line start
            val word = event.modifiers.ctrl || event.modifiers.alt
            return when (event.key) {
                Key.Left -> if (word) WordLeft else Left
                Key.Right -> if (word) WordRight else Right
                Key.Home -> Home
                Key.End -> End
                Key.Delete -> Delete
                Key.Backspace -> if (word) BackspaceWord else Backspace
                else -> null
            }
        }

        /** 0 = whitespace, 1 = word (letters, digits, `_`), 2 = punctuation such as brackets and operators. */
        private fun charClass(c: Char) = when {
            c.isWhitespace() -> 0
            c.isLetterOrDigit() || c == '_' -> 1
            else -> 2
        }

        /** Skips whitespace left of [from], then a run of characters of the same class (a word or punctuation). */
        fun previousWordStart(text: CharSequence, from: Int): Int {
            var i = from
            while (i > 0 && text[i - 1].isWhitespace()) i--
            if (i == 0) return 0
            val cls = charClass(text[i - 1])
            while (i > 0 && charClass(text[i - 1]) == cls) i--
            return i
        }

        /** Skips whitespace right of [from], then a run of characters of the same class (a word or punctuation). */
        fun nextWordEnd(text: CharSequence, from: Int): Int {
            var i = from
            while (i < text.length && text[i].isWhitespace()) i++
            if (i == text.length) return i
            val cls = charClass(text[i])
            while (i < text.length && charClass(text[i]) == cls) i++
            return i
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