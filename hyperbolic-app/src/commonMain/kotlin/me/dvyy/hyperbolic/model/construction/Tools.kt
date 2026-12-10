package me.dvyy.hyperbolic.model.construction

import me.dvyy.engine.core.Scene
import me.dvyy.engine.math.Px
import me.dvyy.engine.math.Vec2
import me.dvyy.engine.math.distanceTo
import me.dvyy.hyperbolic.editor.tools.Tool
import me.dvyy.hyperbolic.model.primitive.*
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

    /** Counts successful picks, so [onPress] can tell whether a click went to the running tool or hit nothing. */
    private var pickCount = 0

    /** What the parked tool's next pick would accept under the cursor, used to show [Construction.hoveredShape]. */
    private var pendingFind: ((Vec2<Px>) -> DisplayedPrimitive<*>?)? = null

    /** Point being dragged on the canvas, from mouse press until release. */
    var dragCallback: ((HyperbolicPoint) -> Unit)? = null

    fun cancel() {
        if (waiting != null || picked.isNotEmpty()) construction.deselectAll()
        waiting = null
        pendingFind = null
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

        /**
         * Keep taking clicks until [find] (or [create] when it finds nothing) returns something not already picked,
         * then select it. Only [find] is used for hovering, so [create] can have side effects.
         */
        private suspend fun <T : HyperbolicShape> pick(
            create: ((Vec2<Px>) -> DisplayedPrimitive<T>?)? = null,
            find: (Vec2<Px>) -> DisplayedPrimitive<T>?,
        ): DisplayedPrimitive<T> {
            while (true) {
                pendingFind = find
                val click = awaitClick()
                pendingFind = null
                val found = find(click) ?: create?.invoke(click) ?: continue
                if (found.name in picked) continue // clicking a selected point again: ignore, don't duplicate
                picked += found.name
                pickCount++
                construction.select(found.name)
                return found
            }
        }

        suspend fun point() = pick { findClosest<HyperbolicPoint>(it, 12.0) }
        suspend fun pointOrCreate() = pick(create = ::createPointAt) { findClosest<HyperbolicPoint>(it, 12.0) }
        suspend fun line() = pick { findClosest<Geodesic>(it) }
        suspend fun circle() = pick { findClosest<Circle>(it) }
        suspend fun triangle() = pick { findClosest<Triangle>(it) }
        suspend fun shape(): DisplayedPrimitive<out HyperbolicShape> =
            pick { findClosest<HyperbolicPoint>(it, 14.0) ?: findClosest<HyperbolicShape>(it) }


        private fun createPointAt(click: Vec2<Px>): DisplayedPrimitive<HyperbolicPoint>? {
            val pt = viewport.pxToHyperbolic(click) ?: return null
            var name = " "
            construction.update { name = nextPointName(); addCells("$name = $pt") }
            @Suppress("UNCHECKED_CAST")
            return construction.get(name) as? DisplayedPrimitive<HyperbolicPoint> // update() evaluates synchronously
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
            construction.update { addCells("${nextShapeName()} = line($a, $b)") }
        }

        Tool.Segment -> tool {
            val a = pointOrCreate()
            val b = pointOrCreate()
            construction.update { addCells("${nextShapeName()} = lineSegment($a, $b)") }
        }

        Tool.Triangle -> tool {
            val a = pointOrCreate()
            val b = pointOrCreate()
            val c = pointOrCreate()
            construction.update { addCells("${nextShapeName()} = triangle($a, $b, $c)") }
        }

        Tool.Midpoint -> tool {
            val a = point()
            val b = point()
            construction.update { addCells("${nextPointName()} = midpoint($a, $b)") }
        }

        Tool.Reflect -> tool {
            val first = shape()
            val second = if (first.primitive is Geodesic) shape() else line()
            val (mirror, target) = if (second.primitive is Geodesic) second to first else first to second
            construction.update {
                val name = if (target.primitive is HyperbolicPoint) nextPointName() else nextShapeName()
                addCells("$name = reflect($mirror, $target)")
            }
        }
        Tool.Translate -> tool {
            val start = point()
            val end = point()
            construction.update {
                addCells("${nextShapeName()} = translate(line($start, $end), dist($start, $end))")
            }
        }

        Tool.Circle -> tool {
            val a = pointOrCreate()
            val b = pointOrCreate()
            construction.update { addCells("${nextShapeName()} = circle($a, dist($a, $b))") }
        }

        Tool.Intersect -> tool {
            val a = shape()
            val b = shape()
            val shapes = runCatching { intersect(a.primitive, b.primitive) }.getOrNull()
            if (shapes != null) {
                construction.update {
                    if (shapes is HyperbolicPoint) addCells("${nextPointName()} = intersect($a, $b)")
                    if (shapes is List<*>) {
                        val names = nextPointNames(shapes.size)
                        addCells("${names.joinToString()} = intersect($a, $b)")
                    }
                }
            }
        }

        Tool.Angle -> tool {
            val a = point()
            val b = point()
            val c = point()
            construction.update {
                addCells("${nextShapeName()} = angle($a, $b, $c)")
            }
        }

        Tool.Area -> tool {
            val a = shape()
            if (a.primitive is Triangle || a.primitive is Circle) {
                construction.update {
                    addCells("${nextShapeName()} = area($a)")
                }
            }
        }

        else -> null // Move / Point / Transform stay as plain click handlers for now
    }

    /** Passes [click] to the running coroutine tool (starting one if needed), returns whether it picked something. */
    /** The shape a press at [cursor] would use with the current tool, without changing anything. */
    private fun findHovered(cursor: Vec2<Px>): DisplayedPrimitive<*>? = when (currentTool) {
        Tool.Move -> findClosest<HyperbolicPoint>(cursor, 14.0) ?: findClosest<HyperbolicShape>(cursor)
        else -> pendingFind?.invoke(cursor)
    }

    private fun resumeTool(click: Vec2<Px>): Boolean {
        if (waiting == null) start(bodyFor(currentTool) ?: return false) // nothing was waiting, start a new tool
        val cont = waiting ?: return false //body finished without suspending
        val picksBefore = pickCount
        waiting = null
        cont.resume(click) // pass new click to continuation
        return pickCount != picksBefore
    }

    /**
     * Applies the current tool to a left press at [click] that the GUI didn't take.
     * Returns false if the press hit nothing the tool could use (e.g. empty space with the Move tool),
     * so the caller can use the drag for something else, like moving the camera.
     */
    fun onPress(click: Vec2<Px>): Boolean {
        if (waiting != null && !selectionMatches()) cancel()
        return when (currentTool) {
            //TODO if we add an awaitFrame helper, we can convert this to a tool as above
            Tool.Move -> { /* existing direct code, no coroutine */
                val dragStartLocation = viewport.pxToHyperbolic(click) ?: return false
                construction.deselectAll()
                val found = findClosest<HyperbolicPoint>(click, 14.0) ?: findClosest<HyperbolicShape>(click) ?: return false
                val originalState = construction.evaluated
                construction.select(found.name)
                dragCallback = callback@{ pos ->
                    val transformation = LorentzMatrix.translation(dragStartLocation, pos)
                    //TODO transforms
                    construction.applyTransform(found.name, originalState, transformation)
                }
                true
            }

            Tool.Point -> {
                val pt = viewport.pxToHyperbolic(click) ?: return false
                construction.update {
                    val name = nextPointName()
                    addCells("$name = $pt")
                }
                true
            }

            else -> resumeTool(click)
        }
    }

    /**
     * Per-frame work: drops a stale tool run, moves the dragged shape, if any, and updates the hovered shape.
     * [canHover] should be false while the cursor is over the GUI.
     */
    context(scene: Scene)
    fun update(canHover: Boolean) {
        if (waiting != null && !selectionMatches()) cancel()
        // Park the tool at its first pick right away, so we know what it accepts before the first click
        if (waiting == null) bodyFor(currentTool)?.let { start(it) }
        val input = scene.engine.inputState
        val hovered = if (canHover && dragCallback == null) findHovered(input.cursorPos) else null
        if (construction.hover(hovered)) scene.engine.requestRedraw()
        dragCallback?.let {
            val currPos = viewport.pxToHyperbolic(input.cursorPos) ?: return@let
            it(currPos)
            if (!input.isLeftClick) dragCallback = null
        }
    }
}