package me.dvyy.hyperbolic.ui.construction

import me.dvyy.engine.core.Key
import me.dvyy.engine.ui.Colors
import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.components.foundation.column
import me.dvyy.engine.ui.components.foundation.popup
import me.dvyy.engine.ui.components.foundation.row
import me.dvyy.engine.ui.components.foundation.spacer
import me.dvyy.engine.ui.components.foundation.surface
import me.dvyy.engine.ui.components.foundation.text
import me.dvyy.engine.ui.components.system.FocusedTextFieldState
import me.dvyy.engine.ui.components.system.basicTextField
import me.dvyy.engine.ui.layout.Fill
import me.dvyy.engine.ui.layout.Wrap
import me.dvyy.engine.ui.layout.dp
import me.dvyy.engine.ui.text.TextHelpers
import me.dvyy.hyperbolic.model.construction.CodeCell
import me.dvyy.hyperbolic.model.construction.Construction
import me.dvyy.hyperbolic.model.construction.EvaluatedCell

private var selected = 0

context(construction: Construction)
fun GUI.algebraLine(line: EvaluatedCell, onTextChanged: (String) -> Unit) = row {
    val source = interactions.peek()
    val annotated = line.annotatedString(theme)
    basicTextField(annotated, height = Wrap.atLeast(40.dp), width = Fill, onTextChanged = onTextChanged)
    val cursorToken = line.cell.tokens.firstOrNull { FocusedTextFieldState.cursorLocation in it.start..it.end }
    if (source.focused && cursorToken != null && cursorToken.lexeme !in construction.functions) {
        val start = TextHelpers.textWidth(annotated, font, fontSize, 0, cursorToken.start)
        val typed = cursorToken.lexeme
        val matches = buildList {
            construction.functions.forEach { if (typed.isEmpty() || it.startsWith(typed)) add(it) }
        }
        if(matches.isEmpty()) return@row
        source.onKeyboardEvent { event ->
            when (event.key) {
                Key.Down -> selected++
                Key.Up -> selected--
                Key.Enter -> {
                    val fill = matches.getOrNull(selected) ?: return@onKeyboardEvent
                    val new = StringBuilder(line.cell.text).setRange(cursorToken.start, cursorToken.end, fill).toString()
                    FocusedTextFieldState.cursorLocation = cursorToken.start + fill.length
                    onTextChanged(new)
                }
            }
        }
        popup {
            row {
                spacer(width = start.dp)
                surface(padding = 4.dp) {
                    column {
                        matches.forEachIndexed { index, element ->
                            val col = if (selected == index) theme.primaryContainer else Colors.transparent
                            surface(color = col, width = Wrap.atLeast(120.dp)) {
                                row {
                                    spacer(width = 4.dp)
                                    text(element)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}