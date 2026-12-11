package me.dvyy.hyperbolic.ui.construction

import androidx.collection.objectListOf
import io.ygdrasil.webgpu.Color
import kotlinx.coroutines.CoroutineScope
import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.components.foundation.*
import me.dvyy.engine.ui.components.system.button
import me.dvyy.engine.ui.components.system.comboBox
import me.dvyy.engine.ui.components.system.intSlider
import me.dvyy.engine.ui.layout.Fill
import me.dvyy.engine.ui.layout.dp
import me.dvyy.engine.ui.text.Lucide
import me.dvyy.engine.ui.text.TextStyle
import me.dvyy.engine.ui.theme.Colors
import me.dvyy.engine.ui.theme.Tailwind
import me.dvyy.hyperbolic.algebra.Expr
import me.dvyy.hyperbolic.algebra.Stmt
import me.dvyy.hyperbolic.algebra.TokenType
import me.dvyy.hyperbolic.model.construction.CellResult
import me.dvyy.hyperbolic.model.construction.Construction
import me.dvyy.hyperbolic.model.construction.DisplayOptions
import me.dvyy.hyperbolic.model.construction.EvaluatedCell
import me.dvyy.hyperbolic.model.primitive.HyperbolicShape
import me.dvyy.hyperbolic.model.primitive.LorentzMatrix
import me.dvyy.hyperbolic.model.primitive.Primitive
import me.dvyy.hyperbolic.render.Viewport
import me.dvyy.hyperbolic.ui.horizontalDivider
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/** Sidebar docked to the left of the screen, with view settings on top and the construction's expressions below. */
context(construction: Construction, viewport: Viewport)
fun GUI.constructionPanel(scope: CoroutineScope) = column(gap = 4.dp) {
    topBar(scope)
    surface(color = Colors.transparent, padding = 4.dp) {
        column(gap = 4.dp) {
            val models = viewport.projections
            text("Model")
            comboBox(viewport.modelNames, models.indexOf(viewport.projection), onSelected = { viewport.setProjection(models[it]) })

            row(gap = 4.dp) {
                button(onClick = { construction.undo() }, colors = theme.secondaryContainerButton) { text("${Lucide.Undo} Undo") }
                button(onClick = { construction.redo() }, colors = theme.secondaryContainerButton) { text("${Lucide.Redo} Redo") }
                button(onClick = { construction.clear() }, colors = theme.secondaryContainerButton) { text("${Lucide.Trash} Clear") }
            }
        }
    }
    //TODO scrollable on overflow
    column {
        provideTextStyle(TextStyle(font = fonts.math, fontSize = 30f)) {
            construction.evaluated.results.forEach { cell ->
                val (line, result, issues) = cell
                column {
                    row(align = Align.Center, gap = 4.dp) {
                        val selected = result is CellResult.Assignments &&
                                result.assignments.any { it.name.lexeme in construction.selectedShapes }
                        if (selected) drawOver {
                            rect(Colors.transparent, theme.primary, borderWidth = 2f, cornerRadius = 4f)
                        }
                        //TODO want to fill height of row
                        surface(color = theme.surfaceContainerHigh, height = 48.dp, width = 48.dp, cornerRadius = 0f) {
                            dragSource { cell }
                            dropTarget<EvaluatedCell> { dropped -> construction.update { move(dropped.cell.id, construction.state.cells.indexOf(cell.cell.id)) } }
                            val source = interactions.source()
                            //TODO stay open if any child is focused
                            if (source.clicked) source.focused = !source.focused //TODO reuse this kind of popup element
                            if (result is CellResult.Assignments && result.assignments.any { it.value is Primitive }) {
                                box(Fill, Fill, alignX = Align.Center, alignY = Align.Center) {
                                    colorSelector(
                                        focused = source.focused,
                                        color = line.render.color,
                                        onChangeColor = {
                                            construction.update { updateCell(line.id, render = DisplayOptions(it)) }
                                            source.focused = false
                                        }
                                    )
                                }
                            }
                        }
                        //TODO this is hardcoded since Fill incorrectly oversizes with previous element and a simple fix for that doesn't work with the spacer after
                        // switch back to Fill when we implement a multi-pass system
                        algebraLine(cell, width = (304).dp, onTextChanged = {
                            construction.update {
                                updateCell(line.id, text = it)
                            }
                        })
                        spacer(weight = 1f)
                        button(onClick = { construction.update { remove(cell.cell) } }, colors = theme.iconButton) { text(Lucide.X.toString()) }
                    }
                    if (line.issues.hasIssues || issues.hasIssues) {
                        // TODO should really show these on hover instead since there can be quite a lot of text
                        provideTextStyle(TextStyle(font = fonts.default, fontSize = 18f)) {
                            surface(color = theme.errorContainer, contentColor = theme.onErrorContainer, padding = 4.dp, width = Fill, borderPx = 0f) {
                                column {
                                    cell.forEachError {
                                        text(it.message)
                                    }
                                }
                            }
                        }
                        spacer(height = 4.dp)
                    }
                    fun drawValue(value: Any?) {
                        row(width = Fill) {
                            spacer(weight = 1f)
                            when (value) {
                                is LorentzMatrix -> {
                                    row(align = Align.Center) {
                                        text("[")
                                        column {
                                            val mat = value.matrix
                                            text("${mat[0, 0].toStringDecimal(1)}, ${mat[0, 1].toStringDecimal(1)}, ${mat[0, 2].toStringDecimal(1)}")
                                            text("${mat[1, 0].toStringDecimal(1)}, ${mat[1, 1].toStringDecimal(1)}, ${mat[1, 2].toStringDecimal(1)}")
                                            text("${mat[2, 0].toStringDecimal(1)}, ${mat[2, 1].toStringDecimal(1)}, ${mat[2, 2].toStringDecimal(1)}")
                                        }
                                        text("]")
                                    }
                                }

                                is HyperbolicShape -> {}

                                is Double -> text("= " + value.toStringDecimal(2))
                                else -> text("= $value")
                            }
                            spacer(width = 4.dp)
                        }
                    }
                    when (result) {
                        is CellResult.Value -> {
                            val expr = (line.stmt as? Stmt.Expression)?.expression
                            if (!isValueVisibleInText(expr, result.value)) drawValue(result.value)
                        }

                        CellResult.Unit -> {}
                        is CellResult.Assignments -> {
                            if (result.assignments.size == 1) {
                                val assignment = result.assignments.first()
                                if (assignment.init is Expr.Literal) {
                                    val value = assignment.init.value
                                    if (value is Double) {
                                        //TODO min, max, step, double slider
                                        intSlider(value.roundToInt(), onValueChange = {
                                            construction.update {
                                                updateExpressions(cell.cell, listOf(assignment.init to it.toString()))
                                            }
                                        }, width = Fill)
                                    }
                                }
                                if (!isValueVisibleInText(assignment.init, assignment.value)) drawValue(assignment.value)
                            }
                        }
                    }

                }
                horizontalDivider()

            }
            row {
                button(onClick = { construction.update { addCells("") } }, 48.dp, 48.dp, colors = theme.iconButton) {
                    box(Fill, Fill, alignX = Align.Center, alignY = Align.Center) { text("${Lucide.Plus}") }
                }
            }
        }
    }
}

/**
 * Whether [expr]'s evaluated [value] can already be read off the source text, so showing `= value` would be redundant.
 *
 * - Literals, groupings, tuples and negated literals are always visible (`3`, `(1, 2)`, `-0.5`).
 * - A single top-level call with visible arguments is treated as a constructor (`point(1, 2)`), unless it
 *   produces a number, in which case it computed something worth showing (`cosh(1)`).
 * - Anything else (variables, binary ops, nested calls) hides the value behind a computation.
 */
private fun isValueVisibleInText(expr: Expr?, value: Any?): Boolean {
    fun isLiteralLike(e: Expr): Boolean = when (e) {
        is Expr.Literal -> true
        is Expr.Grouping -> isLiteralLike(e.expression)
        is Expr.Tuple -> e.elements.all(::isLiteralLike)
        is Expr.Unary -> e.operator.type == TokenType.MINUS && isLiteralLike(e.right)
        else -> false
    }
    return when (expr) {
        null -> false
        is Expr.Call -> value !is Number && expr.arguments.all(::isLiteralLike)
        else -> isLiteralLike(expr)
    }
}

private var tone = 5
private val colors = objectListOf(
    Tailwind.red,
    Tailwind.orange,
    Tailwind.yellow,
    Tailwind.emerald,
    Tailwind.blue,
    Tailwind.violet,
    Tailwind.zinc,
)

private inline fun GUI.colorSelector(focused: Boolean, color: Color, crossinline onChangeColor: (Color) -> Unit) {
    surface(color = if (color == Colors.transparent) Colors.transparent else color, width = 40.dp, height = 40.dp) {
        if (color == Colors.transparent) noColorSlash()
        if (focused) popup(inheritConstraints = false) {
            surface(color = theme.surfaceContainer, borderColor = theme.outlineVariant, borderPx = 1.5f, padding = 4.dp) {
                column(gap = 4.dp) {
                    row(gap = 4.dp) {
                        // Transparent hides the shape, which also excludes it from picking (see Construction.forEach)
                        button(onClick = { onChangeColor(Colors.transparent) }, width = 40.dp, height = 40.dp, colors = theme.secondaryButton.copy(containerColor = theme.surfaceContainerHighest)) {
                            noColorSlash()
                        }
                        colors.forEach {
                            button(onClick = { onChangeColor(it.tone(tone)) }, width = 40.dp, height = 40.dp, colors = theme.primaryButton.copy(containerColor = it.tone(tone))) { }
                        }
                    }
                    provideTextStyle(TextStyle(font = fonts.default, fontSize = defaultFontSize)) {
                        row(gap = 4.dp) {
                            text("Tone $tone")
                            // TODO should update current color if it's equal to a tailwind one, need to know the current color's pallet!
                            intSlider(tone, min = 3, max = 7, onValueChange = { tone = it })
                        }
//                        row(gap = 4.dp) {
//                            text("Opacity")
//                            intSlider(100, min = 0, max = 100, onValueChange = { })
//                        }
                    }
                }
            }
        }
    }
}

/** Photoshop-style "no colour" marker: a red diagonal over the (white) parent, drawn with a Lucide icon. */
private fun GUI.noColorSlash() {
    box(Fill, Fill, alignX = Align.Center, alignY = Align.Center) {
        // Text nodes are lineHeight (1.2em) tall but get clamped to their constraints while the glyph is still drawn
        // from the top, so keep 1.2 * fontSize within the button's 32dp content area or the icon shifts down.
        provideTextStyle(TextStyle(font = fonts.default, fontSize = 26f)) {
            text(Lucide.Slash.toString(), color = Tailwind.red.s500)
        }
    }
}

// TODO LLM impl
fun Double.toStringDecimal(decimalPlaces: Int): String {
    require(decimalPlaces in 0..18) { "decimalPlaces must be in 0..18, was $decimalPlaces" }
    if (isNaN() || isInfinite()) return toString()

    var factor = 1L
    repeat(decimalPlaces) { factor *= 10 }

    val scaledDouble = abs(this) * factor
    // Too large to fit in a Long after scaling: fall back
    if (scaledDouble >= Long.MAX_VALUE.toDouble()) return toString()

    // Round half up (kotlin.math.round rounds half to even)
    val scaled = floor(scaledDouble + 0.5).toLong()
    val intPart = scaled / factor
    val fracPart = scaled % factor

    // Skip the sign when the result rounds to zero, so you don't get "-0.00"
    val sign = if (this < 0 && scaled != 0L) "-" else ""

    return if (decimalPlaces == 0) "$sign$intPart"
    else "$sign$intPart.${fracPart.toString().padStart(decimalPlaces, '0')}"
}