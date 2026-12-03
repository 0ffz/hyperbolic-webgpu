package me.dvyy.hyperbolic.ui.construction

import me.dvyy.engine.core.Key
import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.components.foundation.popup
import me.dvyy.engine.ui.components.foundation.row
import me.dvyy.engine.ui.components.foundation.spacer
import me.dvyy.engine.ui.components.system.FocusedTextFieldState
import me.dvyy.engine.ui.components.system.basicTextField
import me.dvyy.engine.ui.components.system.optionList
import me.dvyy.engine.ui.layout.Length
import me.dvyy.engine.ui.layout.Wrap
import me.dvyy.engine.ui.layout.dp
import me.dvyy.engine.ui.text.TextHelpers
import me.dvyy.engine.ui.text.TextStyle
import me.dvyy.hyperbolic.model.construction.Construction
import me.dvyy.hyperbolic.model.construction.EvaluatedCell

private var selected = 0

context(construction: Construction)
fun GUI.algebraLine(line: EvaluatedCell, width: Length = Wrap, height: Length = Wrap.atLeast(40.dp), onTextChanged: (String) -> Unit) = row {
    val source = interactions.peek()
    val annotated = line.annotatedString(theme)
    basicTextField(annotated, height = height, width = width, onTextChanged = onTextChanged)
    val cursorToken = line.cell.tokens.firstOrNull { FocusedTextFieldState.cursorLocation in it.start..it.end }
    if (source.focused && cursorToken != null && cursorToken.lexeme !in construction.evaluated.globalNames) {
        val start = TextHelpers.textWidth(annotated, font, fontSize, 0, cursorToken.start)
        val typed = cursorToken.lexeme
        val matches = construction.evaluated.globalNames.filter { typed.isEmpty() || it.startsWith(typed) }
        if (matches.isEmpty()) return@row
        // The list can shrink while typing, so keep the highlighted index in range
        selected = selected.mod(matches.size)

        fun complete(fill: String) {
            val new = StringBuilder(line.cell.text).setRange(cursorToken.start, cursorToken.end, fill).toString()
            FocusedTextFieldState.cursorLocation = cursorToken.start + fill.length
            onTextChanged(new)
        }

        source.onKeyboardEvent { event ->
            when (event.key) {
                Key.Down -> selected = (selected + 1).mod(matches.size)
                Key.Up -> selected = (selected - 1).mod(matches.size)
                Key.Enter -> complete(matches[selected])
            }
        }
        popup {
            row {
                spacer(width = start.dp)
                provideTextStyle(TextStyle(fontSize = fontSize - 4f)) {
                    optionList(matches, selected, width = Wrap.atLeast(60.dp), onSelected = { complete(matches[it]) })
                }
            }
        }
    }
}
