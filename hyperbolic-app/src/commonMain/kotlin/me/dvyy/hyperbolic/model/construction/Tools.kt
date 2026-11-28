package me.dvyy.hyperbolic.model.construction

import me.dvyy.engine.core.Scene
import me.dvyy.engine.math.Px
import me.dvyy.engine.math.Vec2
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

    //Thrown when requesting a specific kind of shape but clicked on different kind, caught around the pick scope, just used for control flow
    class PickedDifferentType : Exception(null, null)
    inner class PickScope(
        val clickPos: Vec2<Px>,
    ) {
        private var index = 0

        fun hasSelected() = index < construction.selectedShapes.size

        fun point(): DisplayedPrimitive<HyperbolicPoint> = type<HyperbolicPoint>(24.0) ?: throw PickedDifferentType()

        fun line() = type<Primitive.Geodesic>() ?: throw PickedDifferentType()
        fun circle() = type<Primitive.Circle>() ?: throw PickedDifferentType()

        fun shape() = type<Primitive>()

        inline fun <reified T : Primitive> findClosest(maxDist: Double = Double.MAX_VALUE): DisplayedPrimitive<T>? {
            var closest: DisplayedPrimitive<T>? = null
            var closestDist = maxDist
            val clickHyp = viewport.pxToHyperbolic(clickPos) ?: return null
            construction.forEach<T> {
                var dist = it.primitive.signedDistance(clickHyp)
                if (it.primitive is HyperbolicPoint)
                    dist = (dist + 0.1).coerceAtMost(0.0) //TODO prefer points in terms of px not hyperbolic distance
                if (abs(dist) < closestDist && dist > -0.1f) { //TODO hardcoded constant
                    closest = it
                    closestDist = abs(dist)
                }
            }
            return closest
        }

        private inline fun <reified T : Primitive> type(maxDist: Double = Double.MAX_VALUE): DisplayedPrimitive<T> {
            if (hasSelected()) {
                val currSelected = construction.get(construction.selectedShapes[index++])
                if (currSelected?.primitive is T) return currSelected as DisplayedPrimitive<T>
                else throw PickedDifferentType()
            }
            val closest = findClosest<T>(maxDist)
            if (closest != null) {
                if (closest.name in construction.selectedShapes) throw PickedDifferentType()
                construction.select(closest.name)
                index++
                return closest
            }
            throw PickedDifferentType()
        }

    }


    /** Applies the current tool to [click], a click this frame that the GUI didn't take, if any. */
    context(scene: Scene)
    fun update(click: Vec2<Px>?) {
        if (click != null) run {
            fun pick(block: PickScope.() -> Unit) {
                try {
                    PickScope(click).apply { block() }
                } catch (_: PickedDifferentType) {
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
                    if (first.primitive is Primitive.Geodesic) {// TODO want to be able to read handle here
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