package me.dvyy.hyperbolic.ui

import androidx.compose.ui.unit.IntOffset
import me.dvyy.engine.ui.Colors
import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.components.foundation.*
import me.dvyy.engine.ui.components.system.FocusedTextFieldState
import me.dvyy.engine.ui.components.system.button
import me.dvyy.engine.ui.components.system.inputSurface
import me.dvyy.engine.ui.layout.Wrap
import me.dvyy.engine.ui.layout.dp
import me.dvyy.engine.ui.text.Lucide
import me.dvyy.engine.ui.text.TextStyle
import me.dvyy.hyperbolic.algebra.TokenType
import me.dvyy.hyperbolic.editor.Viewport
import me.dvyy.hyperbolic.model.construction.CodeCell
import me.dvyy.hyperbolic.model.construction.Construction
import me.dvyy.hyperbolic.model.construction.Var
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import kotlin.math.ceil
import kotlin.math.max

/** Sidebar docked to the left of the screen, with view settings on top and the construction's expressions below. */
fun GUI.constructionPanel(construction: Construction, viewport: Viewport) = column(gap = 4.dp) {
    text("Construction") //TODO bold/title style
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
            construction.lines.forEach { line ->
                surface(Colors.transparent, padding = 4.dp) {
                    row(align = Align.Center, gap = 4.dp) {
                        algebraLine(line, onTextChanged = {
                            construction.updateCell(line.id, it)
                        })
                        spacer(weight = 1f)
                        button(onClick = { }, colors = theme.iconButton) { text(Lucide.X.toString()) }
                    }
                }
                horizontalDivider()
            }
            return@provideTextStyle
            construction.state.expressions.forEach { (name, assignment) ->
//                val name = assignment.name
                surface(Colors.transparent, padding = 4.dp) {
                    row(align = Align.Center, gap = 4.dp) {
//                        val icon = when (assignment.expression.type) {
//                            Expressions.geodesicThroughPoints -> Lucide.Spline
//                            Expressions.freePoint -> Lucide.CircleDot
//                            Expressions.circleWithRadius -> Lucide.Circle
//                            Expressions.triangleFromPoints -> Lucide.TriangleRight
//                            else -> Lucide.CircleQuestionMark
//                        }
//                        text("$icon")
                        text(name)
//                        context(construction) {
//                            assignment.forEachArgument { arg ->
//                                arg.ifKind<Double> {
//                                    when (it.atom) {
//                                        is Literal -> text(it.atom.value.toStringDecimal(1))//withStyle(FieldStyles.inline) {
////                                    dragFloat("", it.atom.value.toFloat(), onValueChanged = { new -> it.update(new.lit) })
//                                        is Var -> {}
//                                    }
//                                }
//                                arg.ifKind<HyperbolicPoint> {
//                                    when (it.atom) {
//                                        is Literal -> {}
//                                        is Var -> text(construction.nameOf(it.atom))//pointSlot(construction, it.atom, it.update)
//                                    }
//                                }
//                            }
//                        }
                        spacer(weight = 1f)
//                        button(onClick = { construction.remove(name) }, colors = theme.iconButton) { text(Lucide.X.toString()) }
                    }
                }
                horizontalDivider()
            }
        }
    }
}

fun GUI.algebraLine(line: CodeCell, onTextChanged: (String) -> Unit) = row {
    val builder = AnnotatedStringBuilder(base = TextStyle.Default)
    builder.append(line.text)
    for (token in line.tokens) {
        val color = when (token.type) {
            TokenType.VAR -> theme.primary
            TokenType.LEFT_BRACE, TokenType.RIGHT_BRACE, TokenType.LEFT_PAREN, TokenType.RIGHT_PAREN, TokenType.SEMICOLON -> theme.outline
            else -> null
        }
        if (color != null) builder.style(token.start, token.end, TextStyle(color = color))
    }
    inputSurface {
        val source = interactions.source()
        if (source.clicked) {
            source.focused = true
            FocusedTextFieldState.cursorLocation = 0
            FocusedTextFieldState.scroll = 0
        }

        source.onKeyPress {
            if (it.key == "Backspace") {
                onTextChanged(StringBuilder(line.text).apply {
                    val location = FocusedTextFieldState.cursorLocation--
                    removeRange(location - 1, location)
                }.toString())
            }
        }
        source.onTyped {
            FocusedTextFieldState.cursorLocation++
            FocusedTextFieldState.scroll += 10
            onTextChanged(line.text + it)
        }
        val offset = if (source.focused) FocusedTextFieldState.scroll else -1
        scrollable(IntOffset(-offset, 0), vertical = false) {
//        textCursor()
            val annotatedString = builder.build()
            annotatedText(annotatedString)
        }
    }
}


/** Single line of [text], drawn run by run with each [StyleRun]'s style over the current text style. */
fun GUI.annotatedText(string: AnnotatedString) {
    val (text, runs) = string
    layout.node(Wrap, Wrap) {
        var width = 0
        runs.forEach { width += ceil(font.textWidth(text, it.style.fontSize ?: fontSize, it.start, it.end)).toInt() }
        var height = 0
        runs.forEach { height = max(height, ceil((it.style.font ?: font).lineHeight(it.style.fontSize ?: fontSize)).toInt()) }
        layout(width, height)
        drawBehind {
            var penX = 0f
            runs.forEach {
                penX = textLine(text, font, it.style.fontSize ?: fontSize, it.style.color ?: contentColor, x = penX, start = it.start, end = it.end)
            }
        }
    }
}

/** Boxed point name that other points can be dragged onto to replace it. */
private inline fun GUI.pointSlot(construction: Construction, current: Var<HyperbolicPoint>, onChange: (Var<HyperbolicPoint>) -> Unit) {
//    val name = construction.nameOf(current)
//    text(name)
    // TODO drag/drop
//    dropTarget<Var<HyperbolicPoint>>(onChange)
}
