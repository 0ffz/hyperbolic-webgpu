package me.dvyy.hyperbolic.model.construction

import me.dvyy.engine.core.Scene
import me.dvyy.engine.math.Px
import me.dvyy.engine.math.Vec2
import me.dvyy.engine.math.distanceTo
import me.dvyy.hyperbolic.editor.tools.Tool
import me.dvyy.hyperbolic.model.geometry.LorentzMatrix
import me.dvyy.hyperbolic.model.primitive.Circle
import me.dvyy.hyperbolic.model.primitive.Geodesic
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.HyperbolicShape
import me.dvyy.hyperbolic.render.Viewport
import kotlin.coroutines.*
import kotlin.math.abs

class Tools(
    val viewport: Viewport,
    val construction: Construction,
) {
    var currentTool = Tool.Move
        set(value) {
            if (field != value) cancel(); field = value
        }

    /** The running tool, parked inside awaitClick(). Null when no tool is mid-sequence. */
    private var waiting: Continuation<Vec2<Px>>? = null

    /** Names this run selected, in order. If construction.selectedShapes stops matching, the run is stale. */
    private val picked = mutableListOf<String>()

    /** Point being dragged on the canvas, from mouse press until release. */
    var dragCallback: ((HyperbolicPoint) -> Unit)? = null

    fun cancel() {
        if (waiting != null || picked.isNotEmpty()) construction.deselectAll()
        waiting = null
        picked.clear()
    }

    private fun selectionMatches(): Boolean {
        val sel = construction.selectedShapes
        if (sel.size != picked.size) return false
        for (i in picked.indices) if (sel[i] != picked[i] || construction.get(picked[i]) == null) return false
        return true
    }

    private fun start(body: suspend PickScope.() -> Unit) {
        construction.deselectAll()
        picked.clear()
        body.startCoroutine(PickScope(), Continuation(EmptyCoroutineContext) { result ->
            result.getOrThrow() // rethrow bugs in tool bodies instead of swallowing them
            construction.deselectAll()   // finishing always clears the selection
            picked.clear()
        })
    }

    inner class PickScope {
        private suspend fun awaitClick(): Vec2<Px> = suspendCoroutine { waiting = it }

        /** Keep taking clicks until [find] returns something not already picked, then select it. */
        private suspend inline fun <T : HyperbolicShape> pick(find: (Vec2<Px>) -> DisplayedPrimitive<T>?): DisplayedPrimitive<T> {
            while (true) {
                val found = find(awaitClick()) ?: continue
                if (found.name in picked) continue // clicking a selected point again: ignore, don't duplicate
                picked += found.name
                construction.select(found.name)
                return found
            }
        }

        suspend fun point() = pick { findClosest<HyperbolicPoint>(it, 12.0) }
        suspend fun pointOrCreate() = pick { findClosest<HyperbolicPoint>(it, 12.0) ?: createPointAt(it) }
        suspend fun line() = pick { findClosest<Geodesic>(it) }
        suspend fun circle() = pick { findClosest<Circle>(it) }
        suspend fun shape(): DisplayedPrimitive<out HyperbolicShape> =
            pick { findClosest<HyperbolicPoint>(it, 14.0) ?: findClosest<HyperbolicShape>(it) }


        private fun createPointAt(click: Vec2<Px>): DisplayedPrimitive<HyperbolicPoint>? {
            val pt = viewport.pxToHyperbolic(click) ?: return null
            var name = ' '
            construction.update { name = incrementPointName(); addCells("$name = $pt") }
            @Suppress("UNCHECKED_CAST")
            return construction.get(name.toString()) as? DisplayedPrimitive<HyperbolicPoint> // update() evaluates synchronously
        }

    }

    /**
     * Gets the closest shape to the cursor of type [T] whose closest point is within [maxDist] px away from teh cursor.
     */
    private inline fun <reified T : HyperbolicShape> findClosest(clickPos: Vec2<Px>, maxDist: Double = 12.0): DisplayedPrimitive<T>? {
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

    private fun tool(body: suspend PickScope.() -> Unit) = body

    private fun bodyFor(t: Tool): (suspend PickScope.() -> Unit)? = when (t) {
        Tool.Line -> tool {
            val a = pointOrCreate()
            val b = pointOrCreate()
            construction.update { addCells("${incrementShapeName()} = line($a, $b)") }
        }

        Tool.Triangle -> tool {
            val a = pointOrCreate()
            val b = pointOrCreate()
            val c = pointOrCreate()
            construction.update { addCells("${incrementShapeName()} = triangle($a, $b, $c)") }
        }

        Tool.Midpoint -> tool {
            val a = point()
            val b = point()
            construction.update { addCells("${incrementPointName()} = midpoint($a, $b)") }
        }

        Tool.Reflect -> tool {
            val first = shape()
            val second = if (first.primitive is Geodesic) shape() else line()
            val (mirror, target) = if (second.primitive is Geodesic) second to first else first to second
            construction.update { addCells("${incrementPointName()} = reflect($mirror, $target)") }
        }

        Tool.CircleThroughPoints -> tool {
            val a = pointOrCreate()
            val b = pointOrCreate()
            construction.update { addCells("${incrementShapeName()} = circle($a, dist($a, $b))") }
        }

        else -> null // Move / Point / Transform stay as plain click handlers for now
    }

    fun onClick(click: Vec2<Px>) {
        if (waiting == null) start(bodyFor(currentTool) ?: return) // nothing was waiting, start a new tool
        val cont = waiting ?: return //body finished without suspending
        waiting = null
        cont.resume(click) // pass new click to continuation
    }

    /** Applies the current tool to [click], a click this frame that the GUI didn't take, if any. */
    context(scene: Scene)
    fun update(click: Vec2<Px>?) {
        if (waiting != null && !selectionMatches()) cancel()
        if (click != null) run {
            when (currentTool) {
                //TODO if we add an awaitFrame helper, we can convert this to a tool as above
                Tool.Move -> { /* existing direct code, no coroutine */
                    val dragStartLocation = viewport.pxToHyperbolic(click) ?: return@run
                    construction.deselectAll()
                    val found = findClosest<HyperbolicPoint>(click, 14.0) ?: findClosest<HyperbolicShape>(click) ?: return@run
                    val originalState = construction.evaluated
                    construction.select(found.name)
                    dragCallback = callback@{ pos ->
                        val transformation = LorentzMatrix.translation(dragStartLocation, pos)
                        //TODO transforms
                        construction.applyTransform(found.name, originalState, transformation)
                    }
                }

                Tool.Point -> {
                    val pt = viewport.pxToHyperbolic(click) ?: return@run
                    construction.update {
                        val name = incrementPointName()
                        addCells("$name = $pt")
                    }
                }

                else -> onClick(click)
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