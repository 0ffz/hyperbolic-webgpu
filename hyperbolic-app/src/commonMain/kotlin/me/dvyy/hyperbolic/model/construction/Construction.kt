package me.dvyy.hyperbolic.model.construction

import androidx.collection.objectListOf
import kotlinx.collections.immutable.mutate
import kotlinx.collections.immutable.persistentMapOf
import me.dvyy.hyperbolic.algebra.Expr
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

    var nameToPrimitiveMap = persistentMapOf<String, Primitive>()
    var evaluated = EvaluatedConstruction(state)

    object UpdateContext

    inline fun update(update: context(UpdateContext) () -> Unit) {
        try {
            update(UpdateContext)
        } finally {
            evaluate()
        }
    }

    context(ctx: UpdateContext)
    fun addCells(vararg text: String) {
        var nextId = state.nextCellId
        state = state.copy(cells = state.cells.mutate { list ->
            text.forEach {
                list.add(CodeCell(nextId++, it))
            }
        }, nextCellId = nextId)
    }

    context(ctx: UpdateContext)
    fun updateCell(line: Int, text: String): CodeCell {
        //TODO persistent ids for easier dependency recalculation
//        val id = state.cells.getOrNull(line)?.id ?: state.nextCellId // keep same id if line exists, or get next one
        val newCell = CodeCell(line, text)
        val newList = state.cells.set(line, newCell)
        state = state.copy(cells = newList)
        return newCell
    }

    val functions = objectListOf("line", "midpoint", "triangle", "circle", "boost", "mul")
    fun evaluate() {
        evaluated = EvaluatedConstruction(state)
        val mutated = nameToPrimitiveMap.mutate {
            it.clear()
            evaluated.interpreter.globals.getAll().forEach { (key, value) ->
                if (value is Primitive) it[key] = value
            }
        }
        nameToPrimitiveMap = mutated
    }

    init {
        update {
            addCells(
                "a = (0, 1)",
                "M = boost(1)",
                "b = mul(M, a)",
                "l = line(a, b)",
//            "c = (0, 0)",
            )
        }

//        updateFreePoint(state.cells.first(), HyperbolicPoint(1.0, 1.0))
        evaluate()
    }

    /** State at the last [commit], what [undo] returns to while there are uncommitted edits. */
    private var committed = state
    private val undoStack = ArrayDeque<ConstructionState>()
    private val redoStack = ArrayDeque<ConstructionState>()

    val primitives = mutableListOf<Primitive>()
    val selectedPoints = mutableSetOf<String>()

    //TODO extend to any shape
    fun select(point: String) {
        selectedPoints += point
    }

    fun deselectAll() {
        selectedPoints.clear()
    }

    inline fun <reified T : Primitive> forEach(block: (name: String, primitive: T) -> Unit) {
        for ((handle, primitive) in nameToPrimitiveMap) {
            if (primitive is T) {
                block(handle, primitive)
            }
        }
    }

    context(ctx: UpdateContext)
    fun updateFreePoint(cell: CodeCell, expressions: List<Pair<Expr.Tuple, HyperbolicPoint>>): CodeCell {
        val sorted = expressions.sortedBy { it.first.open.start }
        var shift = 0
        val new = StringBuilder(cell.text)
        sorted.forEach { (expr, value) ->
            val startPoint = expr.open.start + shift
            val endPoint = expr.close.end + shift
            //TODO we want to round visually but store the true double internally, also kotlin will stringify with E scientific notation which our parser doesn't support
            val newText = "(${value.x}, ${value.y})"
            new.setRange(startPoint, endPoint, newText)
            shift += newText.length - (endPoint - startPoint)
        }
        return updateCell(cell.id, new.toString())
    }

    /** Removes [handle] along with every shape that (transitively) depends on it. */
//    fun remove(handle: String) {
//        state.cells.minus()
//        val removed = mutableSetOf<Var<*>>(handle)
//        // Dependencies can point at later shapes (e.g. a slot reassigned by drag-and-drop), so loop until stable
//        do {
//            val before = removed.size
//            for ((other, entry) in state.expressions) {
//                if (other !in removed && entry.expression.uses.any { it in removed }) removed += other
//            }
//        } while (removed.size != before)
//        state = state.copy(expressions = state.expressions.mutate { shapes -> removed.forEach { shapes.remove(it) } })
//    }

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
        evaluate()
    }

    fun redo() {
        // Uncommitted edits would be lost by jumping forward, so treat them as a new branch instead
        if (state != committed) return commit()
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(state)
        state = next
        committed = next
        evaluate()
    }

    private var builtFor: ConstructionState? = null

    /** Rebuilds [primitives], only when [state] changed since the last build. */
    fun build() {
        if (builtFor === state) return
        builtFor = state
        primitives.clear()
        primitives.add(Primitive.Background)
        for ((_, entry) in nameToPrimitiveMap) {
            val primitive = entry
            primitives.add(primitive)
        }
    }

//    fun <T : Primitive> expressionFor(handle: ConstructionHandle<T>): Expression<T> {
//        return state.expressions[handle]?.expression as Expression<T>
//    }

    //    val freePoint = expr2({ a: Variable, b: Variable ->
//        HyperbolicPoint(a.value.toFloat(), b.value.toFloat())
//    })

    fun applyTransform(rootHandle: String, original: EvaluatedConstruction, lorentzMatrix: LorentzMatrix) {
        val cell = original.resolver.assignments[rootHandle] ?: return
        val freePoints = original.resolver.freePoints(cell)
        update {
            freePoints.groupBy { it.first }.forEach { (cell, points) ->
                updateFreePoint(
                    cell,
                    points.map {
                        val pt = evaluated.interpreter.evaluate(it.second) as HyperbolicPoint
                        it.second to lorentzMatrix * pt
                    }
                )
            }
        }
//        val visited = mutableSetOf<Var<*>>()
//        val leaves = mutableSetOf<Var<HyperbolicPoint>>()
//
//        // Collect all free points, we call them "leaves" here
//        fun collectLeaves(handle: Var<*>) {
//            if (visited.contains(handle)) return
//            visited.add(handle)
////            val expr = state.expressions[handle]?.expression ?: return
////            if (expr.type == Expressions.freePoint) {
//////                TODO("Type safety")
////                leaves.add(handle as Var<HyperbolicPoint>)
////            }
////            expr.uses.forEach { collectLeaves(it) }
//        }
//        collectLeaves(rootHandle)

//        state = original.copy(expressions = original.expressions.mutate { shapes ->
//            for (freePoint in leaves) {
//                val assignment = shapes[freePoint] ?: continue
//                val before = assignment.expression.evaluate() as HyperbolicPoint
//                val after = lorentzMatrix * before
//                shapes[freePoint] = Assignment(freePoint, assignment.name, Expressions.freePoint(after.x.lit, after.y.lit))
//            }
//        })
    }
}

