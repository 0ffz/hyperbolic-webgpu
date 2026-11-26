package me.dvyy.hyperbolic.model.construction

import me.dvyy.engine.core.Scene
import me.dvyy.engine.math.Px
import me.dvyy.engine.math.Vec2
import me.dvyy.engine.math.distanceTo
import me.dvyy.hyperbolic.editor.Viewport
import me.dvyy.hyperbolic.editor.tools.Tool
import me.dvyy.hyperbolic.model.geometry.LorentzMatrix
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.Primitive
import kotlin.math.abs

class Tools(
    val viewport: Viewport,
    val construction: Construction,
) {
    var currentTool = Tool.Move

    /** Point being dragged on the canvas, from mouse press until release. */
    var dragCallback: ((HyperbolicPoint) -> Unit)? = null

    /** Closest point within [radius] pixels of [px], measured on screen so far-away points stay grabbable. */
    fun pointNear(px: Vec2<Px>, radius: Double = 24.0): String? {
        var closest: String? = null
        var closestDist = radius
        construction.forEach<HyperbolicPoint> { name, _, point ->
            val dist = viewport.hyperbolicToPx(point).distanceTo(px)
            if (dist <= closestDist) {
                closest = name
                closestDist = dist
            }
        }
        return closest
    }

    /** Applies the current tool to [click], a click this frame that the GUI didn't take, if any. */
    context(scene: Scene)
    fun update(click: Vec2<Px>?) {
        if (click != null) run {
            fun pick(count: Int, onSelected: (List<String>) -> Unit) {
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
                    val dragStartLocation = viewport.pxToHyperbolic(click) ?: return@run
                    val clickHyp = viewport.pxToHyperbolic(click) ?: return@run
                    var handle = pointNear(click)
                    var minDist = Double.MAX_VALUE
                    // Point near always takes priority, if none were found then find closest SDF
                    if (handle == null) construction.forEach<Primitive> { name, _, constructed ->
                        val dist = constructed.signedDistance(clickHyp)
                        if (abs(dist) < minDist && dist > -0.1f) { //TODO hardcoded constant
                            handle = name
                            minDist = abs(dist)
                        }
                    }
                    //TODO handle drag of entire plane when no shape found
                    if (handle == null) {
                        construction.deselectAll()
                        return@run
                    }
                    val originalState = construction.evaluated
                    // TODO if shift clicking, don't deselect
                    if(handle !in construction.selectedPoints) construction.deselectAll()
                    construction.select(handle)
                    dragCallback = callback@{ pos ->
                        val transformation = LorentzMatrix.translation(dragStartLocation, pos)
                        //TODO transforms
                        construction.applyTransform(handle, originalState, transformation)
                    }
                }

                Tool.Point -> {
                    val pt = viewport.pxToHyperbolic(click) ?: return@run
                    construction.update {
                        val name = incrementPointName()
                        addCells("$name = (${pt.x}, ${pt.y})")
                    }
                }

                Tool.Line -> pick(2) { (a, b) ->
                    construction.update {
                        val name = incrementShapeName()
                        addCells("$name = line($a, $b)")
                    }
                }

                Tool.Triangle -> pick(3) { (a, b, c) ->
                    construction.update {
                        val name = incrementShapeName()
                        addCells("$name = triangle($a, $b, $c)")
                    }
                }

                Tool.Transform -> {
                    // TODO Create copy when selecting triangle
                    var triangle: String? = null
                    construction.forEach<Primitive.Triangle> { name, _, constructed ->
                        triangle = name
                    }
                    triangle ?: return@run

//                    construction.add("ccw", Expressions.transform(0f.lit, 0f.lit, 0f.lit))
                }

                Tool.CircleThroughPoints -> pick(2) { (a, b) ->
                    construction.update {
                        val name = incrementShapeName()
                        addCells("$name = circle($a, dist($a, $b))")
                    }
                }

                Tool.Midpoint -> pick(2) { (a, b) ->
                    construction.update {
                        val name = incrementPointName()
                        addCells("$name = midpoint($a, $b)")
                    }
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