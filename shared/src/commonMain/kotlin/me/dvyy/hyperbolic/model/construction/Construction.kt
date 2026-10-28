package me.dvyy.hyperbolic.model.construction

import kotlinx.collections.immutable.mutate
import me.dvyy.hyperbolic.model.geometry.LorentzMatrix
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.Primitive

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
    val selectedPoints = mutableSetOf<ConstructionHandle<HyperbolicPoint>>()

    //TODO extend to any shape
    fun select(point: ConstructionHandle<HyperbolicPoint>) {
        selectedPoints += point
    }

    fun deselectAll() {
        selectedPoints.clear()
    }

    inline fun <reified T : Primitive> forEach(block: (handle: ConstructionHandle<T>, name: String, constructed: T) -> Unit) {
        for ((handle, entry) in state.expressions) {
            val primitive = get(handle)
            if (primitive is T) {
                block(handle as ConstructionHandle<T>, entry.name, primitive)
            }
        }
    }

    fun nameOf(handle: ConstructionHandle<*>): String = state.expressions[handle]?.name ?: "?"

    fun <T : Primitive> add(name: String, type: ExpressionType<T>, vararg args: Any): ConstructionHandle<T> {
        val handle = ConstructionHandle<T>(state.nextId)
//        TODO("Convert args to ExpressionData")
        state = state.copy(expressions = state.expressions.put(handle, Expression(name, handle, type, args)), nextId = state.nextId + 1)
        return handle
    }

    fun freePoint(coordinates: HyperbolicPoint = HyperbolicPoint(0f, 0f)): ConstructionHandle<HyperbolicPoint> {
        val name = state.nextPoint
        state = state.copy(nextPoint = name + 1)
        TODO("type mismatch")
        return add(name.toString(), Expressions.freePoint, coordinates)
    }

//    fun triangle(a: ConstructionHandle<HyperbolicPoint>, b: ConstructionHandle<HyperbolicPoint>, c: ConstructionHandle<HyperbolicPoint>): ConstructionHandle<Triangle> {
//        val name = state.nextTriangle
//        state = state.copy(nextTriangle = name + 1)
//        return add(name.toString(), Expression.Triangle(a, b, c))
//    }

    //TODO memoize primitives
    operator fun <T> get(handle: HandleOrInline<T>): T {
        return when (handle) {
            is Inline<T> -> handle.value
            is ConstructionHandle<T> -> state.expressions[handle]?.expression?.evaluate() as T
        }
    }

    operator fun set(handle: ConstructionHandle<HyperbolicPoint>, point: HyperbolicPoint) {
        val entry = state.expressions[handle] ?: return
        state = state.copy(expressions = state.expressions.put(handle, entry.copy(expression = Expression.FreePoint(point))))
    }

    operator fun <T> set(handle: HandleOrInline<T>, triangle: Expression<T>) {
        val entry = state.expressions[handle] ?: return
//        set(ref.a, triangle.a)
//        set(ref.b, triangle.b)
//        set(ref.c, triangle.c)
        state = state.copy(expressions = state.expressions.put(handle, entry.copy(expression = triangle)))
    }

    /** Removes [handle] along with every shape that (transitively) depends on it. */
    fun <T> remove(handle: ConstructionHandle<T>) {
        val removed = mutableSetOf<ConstructionHandle<*>>(handle)
        // Dependencies can point at later shapes (e.g. a slot reassigned by drag-and-drop), so loop until stable
        do {
            val before = removed.size
            for ((other, entry) in state.expressions) {
                if (other !in removed && entry.expression.dependencies().any { it in removed }) removed += other
            }
        } while (removed.size != before)
        state = state.copy(expressions = state.expressions.mutate { shapes -> removed.forEach { shapes.remove(it) } })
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
        for ((_, entry) in state.expressions) {
            val primitive = entry.expression.evaluate()
            primitives.add(primitive)
        }
    }

    fun <T : Primitive> expressionFor(handle: ConstructionHandle<T>): Expression<T> {
        return state.expressions[handle]?.expression as Expression<T>
    }

//    val freePoint = expr2({ a: Variable, b: Variable ->
//        HyperbolicPoint(a.value.toFloat(), b.value.toFloat())
//    })

    fun applyTransform(rootHandle: ConstructionHandle<*>, original: ConstructionState, lorentzMatrix: LorentzMatrix) {
        val visited = mutableSetOf<ConstructionHandle<*>>()
        val leaves = mutableSetOf<ConstructionHandle<HyperbolicPoint>>()

        // Collect all free points, we call them "leaves" here
        fun collectLeaves(handle: ConstructionHandle<*>) {
            if (visited.contains(handle)) return
            visited.add(handle)
            val shape = state.expressions[handle]?.expression ?: return
            if (shape is Expression.FreePoint) {
                leaves.add(handle as ConstructionHandle<HyperbolicPoint>)
            }
            val deps = shape.dependencies()
            deps.forEach { collectLeaves(it) }
        }
        collectLeaves(rootHandle)

        // Apply our lorentz transform to any free points we found
        state = original.copy(expressions = original.expressions.mutate { shapes ->
            for (freePoint in leaves) {
                val shape = shapes[freePoint] ?: continue
                val before = shape.expression.evaluate() as HyperbolicPoint
                val after = lorentzMatrix * before
                shapes[freePoint] = shape.copy(expression = Expression.FreePoint(after))
            }
        })
    }
}

