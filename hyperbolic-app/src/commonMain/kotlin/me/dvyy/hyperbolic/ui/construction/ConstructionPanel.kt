package me.dvyy.hyperbolic.ui.construction

import korlibs.io.util.toStringDecimal
import me.dvyy.engine.Time
import me.dvyy.engine.ui.Colors
import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.components.foundation.*
import me.dvyy.engine.ui.components.system.button
import me.dvyy.engine.ui.layout.Fill
import me.dvyy.engine.ui.layout.dp
import me.dvyy.engine.ui.text.Lucide
import me.dvyy.engine.ui.text.TextStyle
import me.dvyy.hyperbolic.editor.Viewport
import me.dvyy.hyperbolic.model.construction.CellResult
import me.dvyy.hyperbolic.model.construction.Construction
import me.dvyy.hyperbolic.model.geometry.LorentzMatrix
import me.dvyy.hyperbolic.ui.horizontalDivider
import me.dvyy.hyperbolic.ui.viewControls

/** Sidebar docked to the left of the screen, with view settings on top and the construction's expressions below. */
context(construction: Construction, viewport: Viewport)
fun GUI.constructionPanel() = column(gap = 4.dp) {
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
            construction.evaluated.results.forEach { cell ->
                val (line, result, issues) = cell
                column {
                    surface(color = Colors.transparent, padding = 4.dp) {
                        row(align = Align.Center, gap = 4.dp) {
                            algebraLine(cell, onTextChanged = {
                                construction.update {
                                    updateCell(line.id, it)
                                }
                            })
                            spacer(weight = 1f)
                            button(onClick = { construction.update { remove(cell.cell) } }, colors = theme.iconButton) { text(Lucide.X.toString()) }
                        }
                    }
                    if (line.issues.hasIssues || issues.hasIssues) {
                        // TODO should really show these on hover instead since there can be quite a lot of text
                        provideTextStyle(TextStyle(font = fonts.default, fontSize = 18f)) {
                            surface(color = theme.errorContainer, contentColor = theme.onErrorContainer, padding = 4.dp, width = Fill, borderPx = 0f) {
                                column {
                                    line.issues.forEachError {
                                        text(it.message)
                                    }
                                    issues.forEachError {
                                        text(it.message)
                                    }
                                }
                            }
                        }
                        spacer(height = 4.dp)
                    }
                    when (result) {
                        is CellResult.Value -> when (val value = result.value) {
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

                            is Double -> text("= " + result.value.toStringDecimal(1))
                            else -> text("= " + result.value)
                        }

                        CellResult.Unit -> {}
                        is CellResult.Assignment -> {}
                    }

                }
                horizontalDivider()

            }
            button(onClick = { construction.update { addCells("") } }) { text("${Lucide.Plus}") }
        }
    }
}


