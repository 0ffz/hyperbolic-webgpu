package me.dvyy.hyperbolic.ui

import korlibs.io.util.toStringDecimal
import me.dvyy.engine.ui.components.foundation.Align
import me.dvyy.engine.ui.Colors
import me.dvyy.engine.ui.text.Lucide
import me.dvyy.engine.ui.layout.Fill
import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.components.system.button
import me.dvyy.engine.ui.components.foundation.column
import me.dvyy.engine.ui.components.foundation.row
import me.dvyy.engine.ui.components.foundation.spacer
import me.dvyy.engine.ui.components.foundation.surface
import me.dvyy.engine.ui.components.foundation.text
import me.dvyy.engine.ui.layout.dp
import me.dvyy.hyperbolic.editor.Viewport
import me.dvyy.hyperbolic.model.construction.*
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint

fun GUI.horizontalDivider() = surface(width = Fill, height = 2.dp, color = theme.outlineVariant) {}

/** Sidebar docked to the left of the screen, with view settings on top and the construction's expressions below. */
fun GUI.constructionPanel(construction: Construction, viewport: Viewport) = column(gap = 4) {
    // Takes the rest of the screen's height, scrolling the expressions when they don't fit
    text("Construction")
    viewControls(viewport)
//    panel("Construction", width = 300f, height = Rest, resize = PanelResize.Width, movable = false) {
//    divider()
//    horizontalDivider()
    row(gap = 4) {
        button(onClick = { construction.undo() }, colors = theme.secondaryContainerButton) { text("${Lucide.Undo} Undo") }
        button(onClick = { construction.redo() }, colors = theme.secondaryContainerButton) {
            text("${Lucide.Redo} Redo")
        }
    }
//    scroll("Expressions") {
//        withFont(fonts.math, 32f) {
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
                // Keyed by name, so deleting an expression doesn't shift the ids of widgets in the ones after it
            }
        }
    }
//                dragSource(name, handle)
//                // Placed before the fields so it stays at the end of the row
//                textField(name, name, width = textWidth(name) + 2 * padX + TinyGUI.CARET_WIDTH, onChange = {})
//                //                when (val expr = shape.expression) {
//                //                    Expressions.geodesicThroughPoints -> {
//                //                        dragFloat("rotate", expr.rotation, onValueChanged = {
//                //                            construction[handle as PrimitiveHandle<Primitive.Triangle>] = expr.copy(rotation = it)
//                //                        })
//                //                        dragFloat("translate", expr.boost, onValueChanged = {
//                //                            construction[handle as PrimitiveHandle<Primitive.Triangle>] = expr.copy(boost = it)
//                //                        })
//                //                        dragFloat("invRotate", expr.invRotation, onValueChanged = {
//                //                            construction[handle as PrimitiveHandle<Primitive.Triangle>] = expr.copy(invRotation = it)
//                //                        })
//                //                    }
//                //
//                //                    else -> {}
//                //                }
////                        when (constructed) {
////                            is HyperbolicPoint -> {
////                                val handle = handle as ConstructionHandle<HyperbolicPoint>
////                                // Only points are drag sources, so slots only ever receive point handles
////                                dragSource(name, handle)
////                                val pt = constructed
////                                text("(", alignToFrame = true)
////                                withStyle(FieldStyles.inline) {
////                                    dragFloat("", pt.x, onValueChanged = { construction[handle] = pt.copy(x = it) }, width = 60f)
////                                }
////                                text(",", alignToFrame = true)
////                                withStyle(FieldStyles.inline) {
////                                    dragFloat("", pt.y, onValueChanged = { construction[handle] = pt.copy(y = it) }, width = 60f)
////                                }
////                                text(")", alignToFrame = true)
////                            }
////
////                            is Primitive.Triangle -> {
////                                val handle = handle as ConstructionHandle<Primitive.Triangle>
////                                (construction.expressionFor(handle) as? Expression.Triangle)?.let { expr ->
////                                    text("(", alignToFrame = true)
////                                    pointSlot(construction, expr.a) { construction[handle] = expr.copy(a = it) }
////                                    text(",", alignToFrame = true)
////                                    pointSlot(construction, expr.b) { construction[handle] = expr.copy(b = it) }
////                                    text(",", alignToFrame = true)
////                                    pointSlot(construction, expr.c) { construction[handle] = expr.copy(c = it) }
////                                    text(")", alignToFrame = true)
////                                }
////                            }
////
////                            is Primitive.Circle -> {
////                                val handle = handle as ConstructionHandle<Primitive.Circle>
////                                (construction.expressionFor(handle) as? Expression.Circle)?.let { expr ->
////                                    pointSlot(construction, expr.center) { construction[handle] = expr.copy(center = it) }
////                                    dragFloat("", expr.radius, onValueChanged = { construction[handle] = expr.copy(radius = it) })
////                                }
////                            }
////
////                            is Primitive.Geodesic -> {
////                                val handle = handle as ConstructionHandle<Primitive.Geodesic>
////                                (construction.expressionFor(handle) as? Expression.GeodesicThroughPoints)?.let { expr ->
////                                    pointSlot(construction, expr.a) { construction[handle] = expr.copy(a = it) }
////                                    pointSlot(construction, expr.b) { construction[handle] = expr.copy(b = it) }
////                                }
////
////                            }
////                        }
//            }
//            divider()
//        }
//            }
//        }
//        }
}

/** Boxed point name that other points can be dragged onto to replace it. */
private inline fun GUI.pointSlot(construction: Construction, current: Var<HyperbolicPoint>, onChange: (Var<HyperbolicPoint>) -> Unit) {
    val name = construction.nameOf(current)
    text(name)
    // TODO
//    dropTarget<Var<HyperbolicPoint>>(onChange)
}
