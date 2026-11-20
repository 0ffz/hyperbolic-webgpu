package me.dvyy.hyperbolic.ui

import androidx.compose.ui.unit.IntOffset
import me.dvyy.engine.ui.Colors
import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.components.foundation.*
import me.dvyy.engine.ui.components.system.FocusedTextFieldState
import me.dvyy.engine.ui.components.system.basicTextField
import me.dvyy.engine.ui.components.system.button
import me.dvyy.engine.ui.components.system.inputSurface
import me.dvyy.engine.ui.layout.Fill
import me.dvyy.engine.ui.layout.Wrap
import me.dvyy.engine.ui.layout.dp
import me.dvyy.engine.ui.text.AnnotatedString
import me.dvyy.engine.ui.text.AnnotatedStringBuilder
import me.dvyy.engine.ui.text.Lucide
import me.dvyy.engine.ui.text.LucideIcon
import me.dvyy.engine.ui.text.TextStyle
import me.dvyy.hyperbolic.algebra.TokenType
import me.dvyy.hyperbolic.editor.Viewport
import me.dvyy.hyperbolic.model.construction.CodeCell
import me.dvyy.hyperbolic.model.construction.Construction

private var text = "some text"
/** Sidebar docked to the left of the screen, with view settings on top and the construction's expressions below. */
fun GUI.constructionPanel(construction: Construction, viewport: Viewport) = column(gap = 4.dp) {
    text("Construction") //TODO bold/title style
    val string = AnnotatedStringBuilder(TextStyle(font = font, fontSize = fontSize))
        .append(text)
//        .style(2, 4, TextStyle(fontSize = 30f))
        .build()
    basicTextField(string, onTextChanged = { text = it})

    viewControls(viewport)
    row(gap = 4.dp) {
        button(onClick = { construction.undo() }, colors = theme.secondaryContainerButton) { text("${Lucide.Undo} Undo") }
        button(onClick = { construction.redo() }, colors = theme.secondaryContainerButton) {
            text("${Lucide.Redo} Redo")
        }
    }
    //TODO scrollable on overflow
    column {
        provideTextStyle(TextStyle(font = fonts.math, fontSize = 30f)) {
            construction.state.cells.forEach { line ->
                surface(Colors.transparent, padding = 4.dp) {
                    row(align = Align.Center, gap = 4.dp) {
                        algebraLine(line, onTextChanged = {
                            construction.updateCell(line.id, it)
                            construction.evaluate()
                        })
                        spacer(weight = 1f)
                        button(onClick = { }, colors = theme.iconButton) { text(Lucide.X.toString()) }
                    }
                }
                horizontalDivider()
            }
            button(onClick = { construction.addCells("")}) { text("${Lucide.Plus}") }
        }
    }
}

fun GUI.algebraLine(line: CodeCell, onTextChanged: (String) -> Unit) = row {
    basicTextField(line.annotatedString(theme), height = Wrap.atLeast(40.dp), width = Fill, onTextChanged = onTextChanged)
}
