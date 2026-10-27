package me.dvyy.hyperbolic.model.construction

import korlibs.math.geom.Matrix3
import kotlinx.collections.immutable.mutate
import me.dvyy.engine.helpers.times
import me.dvyy.hyperbolic.model.geometry.LorentzMatrix
import me.dvyy.hyperbolic.model.primitive.Primitive.Triangle
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.Primitive
import kotlin.collections.iterator

/**
 * A construction of hyperbolic shapes. This allows creating shapes in terms of previously constructed shapes.
 *
 * Edits apply to [state] right away, but only enter the undo history on [commit],
 * so a continuous edit like a drag can update every frame and still undo as one step.
 */
class Construction {
    var state = ConstructionState()
        private set
    /** State at the last [commit], what [undo] returns to while there are uncommitted edits. */
    private var committed = state
    private val undoStack = ArrayDeque<ConstructionState>()
    private val redoStack = ArrayDeque<ConstructionState>()

    val primitives = mutableListOf<Primitive>()
    val selectedPoints = mutableSetOf<PrimitiveHandle<HyperbolicPoint>>()

    //TODO extend to any shape
    fun select(point: PrimitiveHandle<HyperbolicPoint>) {
        selectedPoints += point
    }
    fun deselectAll() {
        selectedPoints.clear()
    }
    inline fun <reified T : Primitive> forEach(block: (handle: PrimitiveHandle<T>, name: String, constructed: T) -> Unit) {
        for ((handle, entry) in state.shapes) {
            val primitive = get(handle)
            if (primitive is T) {
                block(handle as PrimitiveHandle<T>, entry.name, primitive)
            }
        }
    }

    fun nameOf(handle: PrimitiveHandle<*>): String = state.shapes[handle]?.name ?: "?"

    fun <T : Primitive> add(name: String, shape: Expression<T>): PrimitiveHandle<T> {
        val handle = PrimitiveHandle<T>(state.nextId)
        state = state.copy(shapes = state.shapes.put(handle, ConstructionState.Entry(name, shape)), nextId = state.nextId + 1)
        return handle
    }

    fun freePoint(coordinates: HyperbolicPoint = HyperbolicPoint(0f, 0f)): PrimitiveHandle<HyperbolicPoint> {
        val name = state.nextPoint
        state = state.copy(nextPoint = name + 1)
        return add(name.toString(), Expression.FreePoint(coordinates))
    }

    fun triangle(a: PrimitiveHandle<HyperbolicPoint>, b: PrimitiveHandle<HyperbolicPoint>, c: PrimitiveHandle<HyperbolicPoint>): PrimitiveHandle<Triangle> {
        val name = state.nextTriangle
        state = state.copy(nextTriangle = name + 1)
        return add(name.toString(), Expression.Triangle(a, b, c))
    }

    operator fun <T> get(handle: PrimitiveHandle<T>): T = state.shapes[handle]?.expression?.evaluate() as T

    operator fun set(handle: PrimitiveHandle<HyperbolicPoint>, point: HyperbolicPoint) {
        val entry = state.shapes[handle] ?: return
        state = state.copy(shapes = state.shapes.put(handle, entry.copy(expression = Expression.FreePoint(point))))
    }

    operator fun <T: Primitive> set(handle: PrimitiveHandle<T>, triangle: Expression<T>) {
        val entry = state.shapes[handle] ?: return
//        set(ref.a, triangle.a)
//        set(ref.b, triangle.b)
//        set(ref.c, triangle.c)
        state = state.copy(shapes = state.shapes.put(handle, entry.copy(expression = triangle)))
    }

    /** Removes [handle] along with every shape that (transitively) depends on it. */
    fun <T : Primitive> remove(handle: PrimitiveHandle<T>) {
        val removed = mutableSetOf<PrimitiveHandle<*>>(handle)
        // Dependencies can point at later shapes (e.g. a slot reassigned by drag-and-drop), so loop until stable
        do {
            val before = removed.size
            for ((other, entry) in state.shapes) {
                if (other !in removed && entry.expression.dependencies().any { it in removed }) removed += other
            }
        } while (removed.size != before)
        state = state.copy(shapes = state.shapes.mutate { shapes -> removed.forEach { shapes.remove(it) } })
    }

    /** Records the current state as one undo step, if anything changed since the last commit. */
    fun commit() {
        if (state == committed) return
        undoStack.addLast(committed)
        redoStack.clear()
        committed = state
    }

    /** Commits the current state and forgets all history, e.g. after setting up an initial construction. */
    fun clearHistory() {
        committed = state
        undoStack.clear()
        redoStack.clear()
    }

    fun undo() {
        commit()
        val previous = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(state)
        state = previous
        committed = previous
    }

    fun redo() {
        // Uncommitted edits would be lost by jumping forward, so treat them as a new branch instead
        if (state != committed) return commit()
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(state)
        state = next
        committed = next
    }

    fun build() {
        primitives.clear()
        primitives.add(Primitive.Background)
        for ((_, entry) in state.shapes) {
            val primitive = entry.expression.evaluate()
            primitives.add(primitive)
        }
    }

    fun <T: Primitive> expressionFor(handle: PrimitiveHandle<T>): Expression<T> {
        return state.shapes[handle]?.expression as Expression<T>
    }

//    val freePoint = expr2({ a: Variable, b: Variable ->
//        HyperbolicPoint(a.value.toFloat(), b.value.toFloat())
//    })

    fun applyTransform(rootHandle: PrimitiveHandle<*>, original: ConstructionState, lorentzMatrix: LorentzMatrix) {
        val visited = mutableSetOf<PrimitiveHandle<*>>()
        val leaves = mutableSetOf<PrimitiveHandle<HyperbolicPoint>>()

        // Collect all free points, we call them "leaves" here
        fun collectLeaves(handle: PrimitiveHandle<*>) {
            if (visited.contains(handle)) return
            visited.add(handle)
            val shape = state.shapes[handle]?.expression ?: return
            if (shape is Expression.FreePoint) {
                leaves.add(handle as PrimitiveHandle<HyperbolicPoint>)
            }
            val deps = shape.dependencies()
            deps.forEach { collectLeaves(it) }
        }
        collectLeaves(rootHandle)

        // Apply our lorentz transform to any free points we found
        state = original.copy(shapes = original.shapes.mutate { shapes ->
            for (freePoint in leaves) {
                val shape = shapes[freePoint] ?: continue
                val before = shape.expression.evaluate() as HyperbolicPoint
                val after = lorentzMatrix * before
                shapes[freePoint] = shape.copy(expression = Expression.FreePoint(after))
            }
        })
    }
}

