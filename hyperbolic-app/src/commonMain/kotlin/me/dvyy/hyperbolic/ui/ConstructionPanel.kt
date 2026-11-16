package me.dvyy.hyperbolic.ui

import korlibs.io.util.toStringDecimal
import me.dvyy.engine.ui.Colors
import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.components.foundation.*
import me.dvyy.engine.ui.components.system.button
import me.dvyy.engine.ui.text.Lucide
import me.dvyy.hyperbolic.editor.Viewport
import me.dvyy.hyperbolic.model.construction.*
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint

/** Sidebar docked to the left of the screen, with view settings on top and the construction's expressions below. */
fun GUI.constructionPanel(construction: Construction, viewport: Viewport) = column(gap = 4) {
    text("Construction") //TODO bold/title style
    viewControls(viewport)
    row(gap = 4) {
        button(onClick = { construction.undo() }, colors = theme.secondaryContainerButton) { text("${Lucide.Undo} Undo") }
        button(onClick = { construction.redo() }, colors = theme.secondaryContainerButton) {
            text("${Lucide.Redo} Redo")
        }
    }
    //TODO scrollable on overflow
    column {
        provideTextStyle(fonts.math) {
            construction.state.expressions.forEach { (handle, assignment) ->
                val name = assignment.name
                surface(Colors.transparent, padding = 4) {
                    row(align = Align.Center, gap = 4) {
                        val icon = when (assignment.expression.type) {
                            Expressions.geodesicThroughPoints -> Lucide.Spline
                            Expressions.freePoint -> Lucide.CircleDot
                            Expressions.circleWithRadius -> Lucide.Circle
                            Expressions.triangleFromPoints -> Lucide.TriangleRight
                            else -> Lucide.CircleQuestionMark
                        }
                        text("$icon")
                        text(name)
                        context(construction) {
                            assignment.forEachArgument { arg ->
                                arg.ifKind<Double> {
                                    when (it.atom) {
                                        is Literal -> text(it.atom.value.toStringDecimal(1))//withStyle(FieldStyles.inline) {
//                                    dragFloat("", it.atom.value.toFloat(), onValueChanged = { new -> it.update(new.lit) })
                                        is Var -> {}
                                    }
                                }
                                arg.ifKind<HyperbolicPoint> {
                                    when (it.atom) {
                                        is Literal -> {}
                                        is Var -> text(construction.nameOf(it.atom))//pointSlot(construction, it.atom, it.update)
                                    }
                                }
                            }
                        }
                        spacer(weight = 1f)
                        button(onClick = { construction.remove(handle) }, colors = theme.iconButton) { text(Lucide.X.toString()) }
                    }
                }
                horizontalDivider()
            }
        }
    }
}

/** Boxed point name that other points can be dragged onto to replace it. */
private inline fun GUI.pointSlot(construction: Construction, current: Var<HyperbolicPoint>, onChange: (Var<HyperbolicPoint>) -> Unit) {
    val name = construction.nameOf(current)
    text(name)
    // TODO drag/drop
//    dropTarget<Var<HyperbolicPoint>>(onChange)
}
