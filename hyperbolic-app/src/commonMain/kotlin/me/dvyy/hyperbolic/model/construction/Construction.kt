package me.dvyy.hyperbolic.model.construction

import androidx.collection.mutableIntIntMapOf
import androidx.collection.objectListOf
import io.ygdrasil.webgpu.Color
import kotlinx.collections.immutable.mutate
import me.dvyy.engine.ui.theme.Tailwind
import me.dvyy.hyperbolic.algebra.Expr
import me.dvyy.hyperbolic.model.geometry.LorentzMatrix
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.Primitive

data class RenderOptions(
    val color: Color,
    val borderWidth: Float = 2f,
)

data class ColoredPrimitive(val primitive: Primitive, val renderOpts: RenderOptions)

/**
 * A construction of hyperbolic shapes. This allows creating shapes in terms of previously constructed shapes.
 *
 * Edits apply to [state] right away, but only enter the undo history on [commit],
 * so a continuous edit like a drag can update every frame and still undo as one step.
 */
class Construction {
    var state = ConstructionState()
        internal set

    var evaluated = EvaluatedConstruction(state)
        internal set

    val updateContext = UpdateContext()


    val functions = objectListOf("line", "midpoint", "triangle", "circle", "boost", "mul", "intersect") //TODO find these automatically

    @PublishedApi
    internal fun evaluate() {
        evaluated = EvaluatedConstruction(state)
//        val mutated = nameToPrimitiveMap.mutate { map ->
//            map.clear()
//            evaluated.interpreter.globals.getAll().forEach { (key, value) ->
//                if (value is Primitive) map[key] = value
//            }
//        }
//        nameToPrimitiveMap = mutated
    }

    inline fun update(update: UpdateContext.() -> Unit) {
        try {
            update(updateContext)
        } finally {
            evaluate()
        }
    }

    inner class UpdateContext() {
        fun updateCell(cellId: Int, text: String? = null, render: RenderOptions? = null): Cell? {
            val oldCell = state.cells[cellId]
            val newCell = Cell(cellId, text ?: oldCell.text, render ?: oldCell.render)
            val index = state.idToIndex.getOrDefault(cellId, -1)
            if (index == -1) return null
            val newList = state.cells.set(cellId, newCell)
            state = state.copy(cells = newList) // indices don't change since update doesn't reoder
            return newCell
        }

        fun addCells(vararg text: String) {
            var nextId = state.nextCellId
            val newList = state.cells.mutate { list ->
                text.forEach {
                    list.add(Cell(nextId++, it, RenderOptions(Tailwind.blue.s500)))
                }
            }
            val newIndices = mutableIntIntMapOf()
            newList.forEachIndexed { index, cell -> newIndices[cell.id] = index }
            state = state.copy(cells = newList, idToIndex = newIndices, nextCellId = nextId)
        }

        fun updateFreePoint(cell: Cell, expressions: List<Pair<Expr.Tuple, HyperbolicPoint>>): Cell? {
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
        fun remove(cell: Cell) {
            state = state.copy(cells = state.cells.remove(cell))
        }
    }

    /** State at the last [commit], what [undo] returns to while there are uncommitted edits. */
    private var committed = state
    private val undoStack = ArrayDeque<ConstructionState>()
    private val redoStack = ArrayDeque<ConstructionState>()

    val selectedPoints = mutableSetOf<String>()

    //TODO extend to any shape
    fun select(point: String) {
        selectedPoints += point
    }

    fun deselectAll() {
        selectedPoints.clear()
    }

    inline fun <reified T : Primitive> forEach(block: (name: String, color: RenderOptions, primitive: T) -> Unit) {
        evaluated.primitives.forEach { (cell, result) ->
            if (result is T) {
                block((cell.result as CellResult.Assignment).name.lexeme, cell.cell.render, result)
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

