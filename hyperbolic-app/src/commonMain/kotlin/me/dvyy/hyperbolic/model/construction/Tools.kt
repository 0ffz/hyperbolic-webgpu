package me.dvyy.hyperbolic.model.construction

import me.dvyy.engine.core.Scene
import me.dvyy.engine.math.Px
import me.dvyy.engine.math.Vec2
import me.dvyy.engine.math.distanceTo
import me.dvyy.hyperbolic.editor.Viewport
import me.dvyy.hyperbolic.editor.tools.Tool
import me.dvyy.hyperbolic.model.geometry.LorentzMatrix
import me.dvyy.hyperbolic.model.primitive.Circle
import me.dvyy.hyperbolic.model.primitive.Geodesic
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.HyperbolicShape
import kotlin.math.abs

class Tools(
    val viewport: Viewport,
    val construction: Construction,
) {
    var currentTool = Tool.Move

    /** Point being dragged on the canvas, from mouse press until release. */
    var dragCallback: ((HyperbolicPoint) -> Unit)? = null

    //Thrown when requesting a specific kind of shape but clicked on different kind, caught around the pick scope, just used for control flow
    class StopSelection : Exception(null, null)
    inner class PickScope(
        val clickPos: Vec2<Px>,
    ) {
        private var index = 0

        fun hasSelected() = index < construction.selectedShapes.size
        fun alreadySelected() = index == -1

        fun point(): DisplayedPrimitive<HyperbolicPoint> = type<HyperbolicPoint>(12.0) ?: throw StopSelection()

        fun line() = type<Geodesic>() ?: throw StopSelection()
        fun circle() = type<Circle>() ?: throw StopSelection()

        fun shape(): DisplayedPrimitive<out HyperbolicShape> {
            return try {
                type<HyperbolicPoint>(14.0, increment = false).also { index++ }
            } catch (_: StopSelection) {
                type<HyperbolicShape>()
            }
        }

        /**
         * Gets the closest shape to the cursor of type [T] whose closest point is within [maxDist] px away from teh cursor.
         */
        inline fun <reified T : HyperbolicShape> findClosest(maxDist: Double = 12.0): DisplayedPrimitive<T>? {
            var closest: DisplayedPrimitive<T>? = null
            var closestDist = Double.MAX_VALUE
            val clickHyp = viewport.pxToHyperbolic(clickPos) ?: return null
            construction.forEach<T> {
                val signedDist = it.primitive.signedDistance(clickHyp)
                val closestPt = it.primitive.closestPoint(clickHyp)
                val visualDist = viewport.hyperbolicToPx(closestPt).distanceTo(clickPos)
                if (abs(visualDist) < closestDist) {
                    // if we clicked outside the shape and were too far away in px, stop here
                    if (signedDist < 0 && visualDist > maxDist) return@forEach
                    closest = it
                    closestDist = abs(visualDist)
                }
            }
            return closest
        }

        private inline fun <reified T : HyperbolicShape> type(maxDist: Double = 12.0, increment: Boolean = true): DisplayedPrimitive<T> {
            if (alreadySelected()) throw StopSelection()
            if (hasSelected()) {
                val currSelected = construction.get(construction.selectedShapes[index])
                if (increment) index++
                if (currSelected?.primitive is T) return currSelected as DisplayedPrimitive<T>
                else throw StopSelection()
            }
            val closest = findClosest<T>(maxDist)
            println("Closest was $closest")
            if (closest != null) {
                if (closest.name in construction.selectedShapes) throw StopSelection()
                construction.select(closest.name)
                index = -1
                return closest
            }
            throw StopSelection()
        }

    }


    /** Applies the current tool to [click], a click this frame that the GUI didn't take, if any. */
    context(scene: Scene)
    fun update(click: Vec2<Px>?) {
        if (click != null) run {
            fun pick(block: PickScope.() -> Unit) {
                try {
                    PickScope(click).apply { block() }
                } catch (_: StopSelection) {
                }
            }
//            fun pick(count: Int, onSelected: (List<String>) -> Unit) {
//                construction.select(handle)
//                if (construction.selectedShapes.size == count) {
//                    onSelected(construction.selectedShapes.toList())
//                    construction.deselectAll()
//                }
//            }
            when (currentTool) {
                // Dragging the new point right away lets press-and-drag place it where the mouse is released
                Tool.Move -> {
                    val dragStartLocation = viewport.pxToHyperbolic(click) ?: return@run
//                    val clickHyp = viewport.pxToHyperbolic(click) ?: return@run
//                    var handle = pointNear(click)
                    pick {
                        construction.deselectAll()
                        val handle = shape()
                        val originalState = construction.evaluated
                        dragCallback = callback@{ pos ->
                            val transformation = LorentzMatrix.translation(dragStartLocation, pos)
                            //TODO transforms
                            construction.applyTransform(handle.name, originalState, transformation)
                        }
                    }
//                    var minDist = Double.MAX_VALUE
//                    // Point near always takes priority, if none were found then find closest SDF
//                    if (handle == null) construction.forEach<Primitive> { name, _, constructed ->
//                        val dist = constructed.signedDistance(clickHyp)
//                        if (abs(dist) < minDist && dist > -0.1f) { //TODO hardcoded constant
//                            handle = name
//                            minDist = abs(dist)
//                        }
//                    }
//                    //TODO handle drag of entire plane when no shape found
//                    if (handle == null) {
//                        construction.deselectAll()
//                        return@run
//                    }
//                    // TODO if shift clicking, don't deselect
//                    if (handle !in construction.selectedShapes) construction.deselectAll()
//                    construction.select(handle)
                }

                Tool.Point -> {
                    val pt = viewport.pxToHyperbolic(click) ?: return@run
                    construction.update {
                        val name = incrementPointName()
                        addCells("$name = (${pt.x}, ${pt.y})")
                    }
                }

                Tool.Line -> pick {
                    val a = point()
                    val b = point()
                    construction.deselectAll()
                    construction.update {
                        val name = incrementShapeName()
                        addCells("$name = line($a, $b)")
                    }
                }

                Tool.Triangle -> pick {
                    val a = point()
                    val b = point()
                    val c = point()
                    construction.update {
                        val name = incrementShapeName()
                        addCells("$name = triangle($a, $b, $c)")
                    }
                }

                Tool.Transform -> {
//                    // TODO Create copy when selecting triangle
//                    var triangle: String? = null
//                    construction.forEach<Primitive.Triangle> { name, _, constructed ->
//                        triangle = name
//                    }
//                    triangle ?: return@run

//                    construction.add("ccw", Expressions.transform(0f.lit, 0f.lit, 0f.lit))
                }

                Tool.CircleThroughPoints -> pick {
                    val a = point()
                    val b = point()
                    construction.deselectAll()

                    construction.update {
                        val name = incrementShapeName()
                        addCells("$name = circle($a, dist($a, $b))")
                    }
                }

                Tool.Midpoint -> pick {
                    val a = point()
                    val b = point()
                    construction.deselectAll()
                    construction.update {
                        val name = incrementPointName()
                        addCells("$name = midpoint($a, $b)")
                    }
                }

                Tool.Intersect -> pick {
                }

                Tool.Reflect -> pick {
                    val first = shape()
                    if (first.primitive is Geodesic) {// TODO want to be able to read handle here
                        val second = shape()
                        construction.deselectAll()
                        construction.update {
                            val name = incrementPointName() //TODO choose based on second
                            addCells("$name = reflect($first, $second)")
                        }
                    } else {
                        val line = line()
                        construction.deselectAll()
                        construction.update {
                            val name = incrementPointName()
                            addCells("$name = reflect($line, $first)")
                        }
                    }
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