package me.dvyy.hyperbolic.model.construction

import me.dvyy.engine.core.Scene
import me.dvyy.engine.ui.TinyGUI
import me.dvyy.hyperbolic.editor.Viewport
import me.dvyy.hyperbolic.editor.tools.Tool
import me.dvyy.hyperbolic.model.construction.Expressions.invoke
import me.dvyy.hyperbolic.model.geometry.LorentzMatrix
import me.dvyy.hyperbolic.model.geometry.Px
import me.dvyy.hyperbolic.model.geometry.Vec2
import me.dvyy.hyperbolic.model.geometry.distanceTo
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.Primitive
import kotlin.math.abs

class Tools(
    val gui: TinyGUI,
    val viewport: Viewport,
    val construction: Construction,
) {
    var currentTool = Tool.Move

    /** Point being dragged on the canvas, from mouse press until release. */
    var dragCallback: ((HyperbolicPoint) -> Unit)? = null

    /** Closest point within [radius] pixels of [px], measured on screen so far-away points stay grabbable. */
    fun pointNear(px: Vec2<Px>, radius: Double = 24.0): Var<HyperbolicPoint>? {
        var closest: Var<HyperbolicPoint>? = null
        var closestDist = radius
        construction.forEach<HyperbolicPoint> { handle, _, point ->
            val dist = viewport.hyperbolicToPx(point).distanceTo(px)
            if (dist <= closestDist) {
                closest = handle
                closestDist = dist
            }
        }
        return closest
    }

    context(scene: Scene)
    fun update() {
        gui.unhandledClick?.let { click ->
            fun pick(count: Int, onSelected: (List<Var<HyperbolicPoint>>) -> Unit) {
                val nearby = pointNear(click) ?: return
                construction.select(nearby)
                if (construction.selectedPoints.size == count) {
                    onSelected(construction.selectedPoints.toList())
                    construction.deselectAll()
                }
            }
            when (currentTool) {
                // Dragging the new point right away lets press-and-drag place it where the mouse is released
                Tool.Move -> {
                    val dragStartLocation = viewport.pxToHyperbolic(click) ?: return@let
                    val clickHyp = viewport.pxToHyperbolic(click) ?: return@let
                    var handle: Var<*>? = pointNear(click)
                    var minDist = Double.MAX_VALUE
                    // Point near always takes priority, if none were found then find closest SDF
                    if (handle == null) construction.forEach<Primitive> { h, name, constructed ->
                        val dist = constructed.signedDistance(clickHyp)
                        if (abs(dist) < minDist && dist > -0.1f) { //TODO hardcoded constant
                            handle = h
                            minDist = abs(dist)
                        }
                    }
                    //TODO handle drag of entire plane when no shape found
                    if (handle == null) return@let
                    val originalState = construction.state
                    dragCallback = callback@{ pos ->
                        val transformation = LorentzMatrix.translation(dragStartLocation, pos)
                        construction.applyTransform(handle, originalState, transformation)
                    }
                }

                Tool.Point -> {
                    val pt = viewport.pxToHyperbolic(click) ?: return@let
                    construction.freePoint(pt)
                }

                Tool.Geodesic -> pick(2) { (a, b) ->
                    construction.add("geo", Expressions.geodesicThroughPoints(a, b))
                }

                Tool.Triangle -> pick(3) { (a, b, c) ->
                    construction.add("triangle", Expressions.triangleFromPoints(a, b, c))
                }

                Tool.Transform -> {
                    // TODO Create copy when selecting triangle
                    var triangle: Var<Primitive.Triangle>? = null
                    construction.forEach<Primitive.Triangle> { h, name, constructed ->
                        triangle = h
                    }
                    triangle ?: return@let
//                        construction.add("ccw", Expression.TriangleTransform(triangle, 0f, 0f, 0f))
                }

                Tool.CircleThroughPoints -> pick(2) { (a, b) ->
                    construction.add("circle", Expressions.circleThroughPoints(a, b))
                }

                Tool.Midpoint -> pick(2) { (a, b) ->
                    construction.add("mid", Expressions.midpoint(a, b))
                }
                Tool.Intersect -> pick(2) { (a, b) ->
//                    construction.add("intersect", Expressions.intersection(a, b))
                }
            }
        }
        val input = scene.engine.inputState
        dragCallback?.let {
            val currPos = viewport.pxToHyperbolic(input.cursorPos) ?: return@let
            it(currPos)
            if (!input.isLeftClick) dragCallback = null
        }
    }
}