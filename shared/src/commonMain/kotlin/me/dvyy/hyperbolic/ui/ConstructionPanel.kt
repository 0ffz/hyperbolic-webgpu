package me.dvyy.hyperbolic.ui

import korlibs.math.geom.Vector2F
import me.dvyy.engine.ui.ButtonStyles
import me.dvyy.engine.ui.Col
import me.dvyy.engine.ui.FieldStyles
import me.dvyy.engine.ui.TinyGUI
import me.dvyy.engine.ui.icons.Lucide
import me.dvyy.hyperbolic.model.construction.*
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.Primitive
import kotlin.reflect.typeOf

fun TinyGUI.constructionPanel(construction: Construction) {
    val width = 300f
    val nameTextWidth = calcTextSize("  A").x
    panel("Construction", width) {
        horizontal {
            button("${Lucide.Undo} Undo") { construction.undo() }
            button("${Lucide.Redo} Redo") { construction.redo() }
        }
        withFont(fonts.math, 32f) {
            construction.state.expressions.forEach { (handle, shape) ->
                val icon = when (shape.expression.type) {
                    Expressions.geodesicThroughPoints -> Lucide.Spline
                    else -> Lucide.CircleQuestionMark
                }
                shape.expression.forEachSlot { slot, inline, update ->
                    text(slot.name)
                    when (slot.type) {
                        typeOf<Float>() -> {
                            //TODO we want to know when something is inline vs a handle
                            val inline = inline as Inline<Float>
                            withStyle(FieldStyles.inline) {
                                dragFloat("", inline.value, onValueChanged = { update(Inline(it)) }, width = 60f)
                            }
                        }
                    }
                }
//                when (val expr = shape.expression) {
//                    Expressions.geodesicThroughPoints -> {
//                        dragFloat("rotate", expr.rotation, onValueChanged = {
//                            construction[handle as PrimitiveHandle<Primitive.Triangle>] = expr.copy(rotation = it)
//                        })
//                        dragFloat("translate", expr.boost, onValueChanged = {
//                            construction[handle as PrimitiveHandle<Primitive.Triangle>] = expr.copy(boost = it)
//                        })
//                        dragFloat("invRotate", expr.invRotation, onValueChanged = {
//                            construction[handle as PrimitiveHandle<Primitive.Triangle>] = expr.copy(invRotation = it)
//                        })
//                    }
//
//                    else -> {}
//                }
                withStyle(ButtonStyles.icon) {
                    //TODO button should be right-aligned
                    button(Lucide.X.toString()) {
                        construction.remove(handle)
                    }
                }

            }
            construction.forEach<Primitive> { handle, name, constructed ->
                withId(name) {
                    horizontal {
                        val icon = when (constructed) {
                            is Primitive.Triangle -> Lucide.TriangleRight
                            is HyperbolicPoint -> Lucide.CircleDot
                            is Primitive.Geodesic -> Lucide.Spline
                            is Primitive.Circle -> Lucide.Circle
                            Primitive.Background -> {
                                return@horizontal
                            }

                        }
                        text("$icon", alignToFrame = true)
                        val nameWidth = calcTextSize(name).x
                        val shift = nameTextWidth - nameWidth
                        if (shift > 0) appendCursor(Vector2F(nameTextWidth - nameWidth, 0))
                        text("$name: ", alignToFrame = true)
                        when (constructed) {
                            is HyperbolicPoint -> {
                                val handle = handle as ConstructionHandle<HyperbolicPoint>
                                // Only points are drag sources, so slots only ever receive point handles
                                dragSource(name, handle)
                                val pt = constructed
                                text("(", alignToFrame = true)
                                withStyle(FieldStyles.inline) {
                                    dragFloat("", pt.x, onValueChanged = { construction[handle] = pt.copy(x = it) }, width = 60f)
                                }
                                text(",", alignToFrame = true)
                                withStyle(FieldStyles.inline) {
                                    dragFloat("", pt.y, onValueChanged = { construction[handle] = pt.copy(y = it) }, width = 60f)
                                }
                                text(")", alignToFrame = true)
                            }

                            is Primitive.Triangle -> {
                                val handle = handle as ConstructionHandle<Primitive.Triangle>
                                (construction.expressionFor(handle) as? Expression.Triangle)?.let { expr ->
                                    text("(", alignToFrame = true)
                                    pointSlot(construction, expr.a) { construction[handle] = expr.copy(a = it) }
                                    text(",", alignToFrame = true)
                                    pointSlot(construction, expr.b) { construction[handle] = expr.copy(b = it) }
                                    text(",", alignToFrame = true)
                                    pointSlot(construction, expr.c) { construction[handle] = expr.copy(c = it) }
                                    text(")", alignToFrame = true)
                                }
                            }

                            is Primitive.Circle -> {
                                val handle = handle as ConstructionHandle<Primitive.Circle>
                                (construction.expressionFor(handle) as? Expression.Circle)?.let { expr ->
                                    pointSlot(construction, expr.center) { construction[handle] = expr.copy(center = it) }
                                    dragFloat("", expr.radius, onValueChanged = { construction[handle] = expr.copy(radius = it) })
                                }
                            }

                            is Primitive.Geodesic -> {
                                val handle = handle as ConstructionHandle<Primitive.Geodesic>
                                (construction.expressionFor(handle) as? Expression.GeodesicThroughPoints)?.let { expr ->
                                    pointSlot(construction, expr.a) { construction[handle] = expr.copy(a = it) }
                                    pointSlot(construction, expr.b) { construction[handle] = expr.copy(b = it) }
                                }

                            }
                        }
                        withStyle(ButtonStyles.icon) {
                            //TODO button should be right-aligned
                            button(Lucide.X.toString()) {
                                construction.remove(handle)
                            }
                        }
                    }
                    rect(color(Col.Border), Vector2F(width, 2f))
                }
            }
        }
    }
}

/** Boxed point name that other points can be dragged onto to replace it. */
private inline fun TinyGUI.pointSlot(construction: Construction, current: ConstructionHandle<HyperbolicPoint>, onChange: (ConstructionHandle<HyperbolicPoint>) -> Unit) {
    padding(padding.copy(x = 1f)) {
        text(construction.nameOf(current))
    }
//    drawRect(lastItemPos, lastItemSize, Colors.transparent, color(Col.Border), 2f)
    dropTarget(onChange)
}