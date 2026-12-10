package me.dvyy.hyperbolic.model.construction

import androidx.collection.ObjectList
import androidx.collection.mutableObjectListOf
import me.dvyy.engine.ui.theme.Tailwind
import me.dvyy.hyperbolic.algebra.Expr
import me.dvyy.hyperbolic.model.primitive.LorentzMatrix
import me.dvyy.hyperbolic.model.primitive.Primitive

/**
 * A construction of hyperbolic shapes. This allows creating shapes in terms of previously constructed shapes.
 *
 * Edits apply to [state] right away, but only enter the undo history on [commit],
 * so a continuous edit like a drag can update every frame and still undo as one step.
 */
class Construction {
    /**
     * Current parsed construction source code. May or may not have been evaluated.
     *
     * [update] allows changing this value several times before calling [evaluate] at the end.
     */
    var state = ConstructionState()
        internal set

    /** Evaluated state, contains runtime error info and calculated values. */
    var evaluated = EvaluatedConstruction(state)
        internal set

    /** Shapes the user has selected in order of first selection. Used for rendering and in order by [Tools.PickScope]. */
    val selectedShapes: ObjectList<String>
        field = mutableObjectListOf<String>()

    /** The shape currently being hovered. Pressing left click would select this shape if it's not already selected. */
    var hoveredShape: DisplayedPrimitive<*>? = null
        private set

    @PublishedApi
    internal val updateContext = UpdateContext() // Single instance of object so we avoid alloc

    /** State at the last [commit], what [undo] returns to while there are uncommitted edits.
     * Used to prevent user drag updates from polluting the undo stack, only committing once let go. */
    private var committed = state
    private val undoStack = ArrayDeque<ConstructionState>()
    private val redoStack = ArrayDeque<ConstructionState>()
    private var evaluatedFor: ConstructionState? = null

    @PublishedApi
    internal fun evaluate() {
        if (evaluatedFor !== state) {
            evaluated = EvaluatedConstruction(state)
            evaluatedFor = state
        }
    }

    /**
     * Context for updating [state], makes sure [evaluate] runs after the block finishes if changes were made.
     */
    inline fun update(update: UpdateContext.() -> Unit) {
        try {
            update(updateContext)
        } finally {
            evaluate()
        }
    }

    fun get(name: String) = evaluated.primitivesByName[name]

    fun select(point: String) {
        selectedShapes += point
    }

    fun deselectAll() = selectedShapes.clear()

    /** Sets [hoveredShape], returns whether it changed (by name, since re-evaluating creates new instances). */
    fun hover(shape: DisplayedPrimitive<*>?): Boolean {
        val changed = shape?.name != hoveredShape?.name
        hoveredShape = shape
        return changed
    }

    fun isHovered(name: String) = hoveredShape?.name == name

    /** Loop over all visible primitives of type [T]. */
    inline fun <reified T : Primitive> forEach(block: (DisplayedPrimitive<T>) -> Unit) {
        evaluated.primitives.forEach {
            @Suppress("UNCHECKED_CAST")
            if (it.displayOptions.isVisible && it.primitive is T) block(it as DisplayedPrimitive<T>)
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

    fun clear() {
        update {
            state = ConstructionState()
        }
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

    fun applyTransform(rootHandle: String, original: EvaluatedConstruction, lorentzMatrix: LorentzMatrix) {
        val cell = original.resolver.assignments[rootHandle] ?: return
        // null when paths disagree on where a point should go, so skip the drag entirely
        val moved = original.resolver.freePoints(lorentzMatrix, cell) ?: return
        update {
            moved.entries.groupBy { it.key.cell }.forEach { (cell, points) ->
                updateExpressions(cell, points.map { it.key.tuple to it.value.toString() })
            }
        }
    }

    inner class UpdateContext {
        fun updateCell(cellId: Int, text: String? = null, render: DisplayOptions? = null): Cell? {
            val oldCell = state[cellId] ?: return null
            val newCell = oldCell.update(text, render)
            state = state.copy(cells = state.cells.update(newCell))
            return newCell
        }

        fun addCells(vararg text: String) {
            var nextId = state.nextCellId
            val newCells = text.map { Cell(nextId++, it, DisplayOptions(Tailwind.blue.s500)) }
            state = state.copy(cells = state.cells.add(newCells), nextCellId = nextId)
        }

        /** Removes every cell and adds new ones with [text], e.g. when loading a construction from a file. */
        fun replaceCells(text: List<String>) {
            state = state.copy(cells = CellList.Empty)
            addCells(*text.toTypedArray())
        }

        /** Moves the cell with [cellId] to [index], so dropping it onto another cell takes that cell's place. */
        fun move(cellId: Int, index: Int) {
            state = state.copy(cells = state.cells.move(cellId, index))
        }

        fun updateExpressions(cell: Cell, expressions: List<Pair<Expr, String>>): Cell? {
            val sorted = expressions.sortedBy { it.first.start }
            var shift = 0
            val new = StringBuilder(cell.text)
            sorted.forEach { (expr, newText) ->
                val startPoint = expr.start + shift
                val endPoint = expr.end + shift
                //TODO we want to round visually but store the true double internally, also kotlin will stringify with E scientific notation which our parser doesn't support
                new.setRange(startPoint, endPoint, newText)
                shift += newText.length - (endPoint - startPoint)
            }
            return updateCell(cell.id, new.toString())
        }

        fun nextPointName(): String = state.cells.nextPointName()

        fun nextPointNames(n: Int): List<String> = state.cells.nextPointNames(n)

        fun nextShapeName(): String = state.cells.nextShapeName()

        fun nextShapeNames(n: Int): List<String> = state.cells.nextShapeNames(n)

        /** Removes [cell], cells referencing it are left as is. */
        fun remove(cell: Cell) {
            state = state.copy(cells = state.cells.remove(cell.id))
        }
    }
}
