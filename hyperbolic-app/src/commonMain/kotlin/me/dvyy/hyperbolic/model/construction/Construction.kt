package me.dvyy.hyperbolic.model.construction

import kotlinx.collections.immutable.mutate
import kotlinx.collections.immutable.toPersistentList
import me.dvyy.hyperbolic.model.construction.Expressions.invoke
import me.dvyy.hyperbolic.model.geometry.LorentzMatrix
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.Primitive
import kotlin.math.exp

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
    val selectedPoints = mutableSetOf<Var<HyperbolicPoint>>()

    //TODO extend to any shape
    fun select(point: Var<HyperbolicPoint>) {
        selectedPoints += point
    }

    fun deselectAll() {
        selectedPoints.clear()
    }

    inline fun <reified T : Primitive> forEach(block: (handle: Var<T>, name: String, constructed: T) -> Unit) {
        for ((handle, entry) in state.expressions) {
            val primitive = get(handle)
            if (primitive is T) {
                block(handle as Var<T>, entry.name, primitive)
            }
        }
    }

    fun nameOf(handle: Var<*>): String = state.expressions[handle]?.name ?: "?"

    fun <T : Primitive> add(name: String, expression: Expression<*, T>): Var<T> {
        val handle = Var<T>(state.nextId)
        state = state.copy(expressions = state.expressions.put(handle, Assignment(handle, name, expression)), nextId = state.nextId + 1)
        return handle
    }

    fun freePoint(coordinates: HyperbolicPoint = HyperbolicPoint(0f, 0f)): Var<HyperbolicPoint> {
        val name = state.nextPoint
        state = state.copy(nextPoint = name + 1)
        return add(name.toString(), Expressions.freePoint(coordinates.x.lit, coordinates.y.lit))
    }

    //    fun triangle(a: ConstructionHandle<HyperbolicPoint>, b: ConstructionHandle<HyperbolicPoint>, c: ConstructionHandle<HyperbolicPoint>): ConstructionHandle<Triangle> {
//        val name = state.nextTriangle
//        state = state.copy(nextTriangle = name + 1)
//        return add(name.toString(), Expression.Triangle(a, b, c))
//    }
    /**
     * Values of each [Var] evaluated for [cachedFor]. States are immutable and every edit makes a new one,
     * so comparing by identity is enough to know when the cache is stale. Each [Var] then evaluates once per edit
     * instead of once per lookup (and once per path through the dependency graph).
     */
    private val cache = HashMap<Var<*>, Any?>()
    private var cachedFor: ConstructionState? = null

    operator fun <T> get(handle: Atom<T>): T {
        return when (handle) {
            is Literal<T> -> handle.value
            is Var<T> -> {
                if (cachedFor !== state) {
                    cache.clear()
                    cachedFor = state
                }
                // Not getOrPut: evaluating recursively fills in dependencies, and the value may be null
                if (handle in cache) cache[handle] as T
                else (state.expressions[handle]?.expression?.evaluate() as T).also { cache[handle] = it }
            }
        }
    }

    operator fun <T> set(handle: Var<T>, expression: Expression<*, T>) {
        state = state.copy(expressions = state.expressions.put(handle, Assignment(handle, nameOf(handle), expression)))
    }

    /** Removes [handle] along with every shape that (transitively) depends on it. */
    fun <T> remove(handle: Var<T>) {
        val removed = mutableSetOf<Var<*>>(handle)
        // Dependencies can point at later shapes (e.g. a slot reassigned by drag-and-drop), so loop until stable
        do {
            val before = removed.size
            for ((other, entry) in state.expressions) {
                if (other !in removed && entry.expression.uses.any { it in removed }) removed += other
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

    private var builtFor: ConstructionState? = null

    /** Rebuilds [primitives], only when [state] changed since the last build. */
    fun build() {
        if (builtFor === state) return
        builtFor = state
        primitives.clear()
        primitives.add(Primitive.Background)
        for ((_, entry) in state.expressions) {
            val primitive = entry.expression.evaluate()
            if(primitive is Primitive) primitives.add(primitive)
        }
    }

//    fun <T : Primitive> expressionFor(handle: ConstructionHandle<T>): Expression<T> {
//        return state.expressions[handle]?.expression as Expression<T>
//    }

//    val freePoint = expr2({ a: Variable, b: Variable ->
//        HyperbolicPoint(a.value.toFloat(), b.value.toFloat())
//    })

    fun applyTransform(rootHandle: Var<*>, original: ConstructionState, lorentzMatrix: LorentzMatrix) {
        val visited = mutableSetOf<Var<*>>()
        val leaves = mutableSetOf<Var<HyperbolicPoint>>()

        // Collect all free points, we call them "leaves" here
        fun collectLeaves(handle: Var<*>) {
            if (visited.contains(handle)) return
            visited.add(handle)
            val expr = state.expressions[handle]?.expression ?: return
            if(expr.type == Expressions.freePoint) {
//                TODO("Type safety")
                leaves.add(handle as Var<HyperbolicPoint>)
            }
            expr.uses.forEach { collectLeaves(it) }
        }
        collectLeaves(rootHandle)

        // Apply our lorentz transform to any free points we found
        state = original.copy(expressions = original.expressions.mutate { shapes ->
            for (freePoint in leaves) {
                val assignment = shapes[freePoint] ?: continue
                val before = assignment.expression.evaluate() as HyperbolicPoint
                val after = lorentzMatrix * before
                shapes[freePoint] = Assignment(freePoint, assignment.name, Expressions.freePoint(after.x.lit, after.y.lit))
            }
        })
    }
}

