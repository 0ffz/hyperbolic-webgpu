package me.dvyy.hyperbolic.model.construction

import androidx.collection.mutableIntIntMapOf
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
        internal set

    var nameToPrimitiveMap = persistentMapOf<String, Primitive>()
    var evaluated = EvaluatedConstruction(state)

    val updateContext = UpdateContext()

    inner class UpdateContext() {
        fun updateCell(cellId: Int, text: String): CodeCell? {
            val newCell = CodeCell(cellId, text)
            val index = state.idToIndex.getOrDefault(cellId, -1)
            if(index == -1) return null
            val newList = state.cells.set(cellId, newCell)
            state = state.copy(cells = newList) // indices don't change since update doesn't reoder
            return newCell
        }

        fun addCells(vararg text: String) {
            var nextId = state.nextCellId
            val newList = state.cells.mutate { list ->
                text.forEach {
                    list.add(CodeCell(nextId++, it))
                }
            }
            val newIndices = mutableIntIntMapOf()
            newList.forEachIndexed { index, cell -> newIndices[cell.id] = index }
            state = state.copy(cells = newList, idToIndex = newIndices, nextCellId = nextId)
        }

        fun updateFreePoint(cell: CodeCell, expressions: List<Pair<Expr.Tuple, HyperbolicPoint>>): CodeCell? {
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

        fun incrementPointName(): Char {
            state = state.copy(nextPoint = state.nextPoint + 1)
            return state.nextPoint
        }

        fun incrementShapeName(): Char {
            state = state.copy(nextTriangle = state.nextTriangle + 1)
            return state.nextTriangle
        }

        /** Removes [handle] along with every shape that (transitively) depends on it. */
        fun remove(cell: CodeCell) {
            state = state.copy(cells = state.cells.remove(cell))
        }
    }

    inline fun update(update: UpdateContext.() -> Unit) {
        try {
            update(updateContext)
        } finally {
            evaluate()
        }
    }

    val functions = objectListOf("line", "midpoint", "triangle", "circle", "boost", "mul", "intersect") //TODO find these automatically
    fun evaluate() {
        evaluated = EvaluatedConstruction(state)
        val mutated = nameToPrimitiveMap.mutate { map ->
            map.clear()
            evaluated.interpreter.globals.getAll().forEach { (key, value) ->
                if (value is Primitive) map[key] = value
            }
        }
        nameToPrimitiveMap = mutated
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

