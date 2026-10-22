package me.dvyy.hyperbolic.ui

import me.dvyy.engine.ui.ButtonColors
import me.dvyy.engine.ui.Colors
import me.dvyy.engine.ui.TinyGUI
import me.dvyy.engine.ui.icons.Lucide
import me.dvyy.hyperbolic.model.construction.Construction
import me.dvyy.hyperbolic.model.construction.Expression
import me.dvyy.hyperbolic.model.construction.PrimitiveHandle
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.Primitive

fun TinyGUI.constructionPanel(construction: Construction) {
    horizontal {
        button("${Lucide.Undo} Undo") { construction.undo() }
        button("${Lucide.Redo} Redo") { construction.redo() }
    }
    withFont(fonts.math, 28f) {
        construction.forEach<Primitive> { handle, name, constructed ->
            withId(name) {
                horizontal {
                    val icon = when (constructed) {
                        is Primitive.Triangle -> Lucide.TriangleRight
                        is HyperbolicPoint -> Lucide.CircleDot
                        is Primitive.Geodesic -> TODO()
                        Primitive.Background -> {
                            return@horizontal
                        }
                    }
                    text("$icon $name: ", alignToFrame = true)
                    when (constructed) {
                        is HyperbolicPoint -> {
                            val handle = handle as PrimitiveHandle<HyperbolicPoint>
                            // Only points are drag sources, so slots only ever receive point handles
                            dragSource(name, handle)
                            val pt = constructed
                            text("(", alignToFrame = true)
                            dragFloat("", pt.x, onValueChanged = { construction[handle] = pt.copy(x = it) })
                            text(",", alignToFrame = true)
                            dragFloat("", pt.y, onValueChanged = { construction[handle] = pt.copy(y = it) })
                            text(")", alignToFrame = true)
                        }

                        is Primitive.Triangle -> {
                            val handle = handle as PrimitiveHandle<Primitive.Triangle>
                            (construction.expressionFor(handle) as? Expression.Triangle)?.let { expr ->
                                pointSlot(construction, expr.a) { construction[handle] = expr.copy(a = it) }
                                pointSlot(construction, expr.b) { construction[handle] = expr.copy(b = it) }
                                pointSlot(construction, expr.c) { construction[handle] = expr.copy(c = it) }
                            }
                        }
                    }
                    withButtonColors(ButtonColors.gray) {
                        button(Lucide.X.toString()) {
                            construction.remove(handle)
                        }
                    }
                }
            }
        }
    }
}

/** Boxed point name that other points can be dragged onto to replace it. */
private inline fun TinyGUI.pointSlot(construction: Construction, current: PrimitiveHandle<HyperbolicPoint>, onChange: (PrimitiveHandle<HyperbolicPoint>) -> Unit) {
    padding { text(construction.nameOf(current)) }
    drawRect(lastItemPos, lastItemSize, Colors.transparent, Colors.backgroundBorder, 2f)
    dropTarget(onChange)
}