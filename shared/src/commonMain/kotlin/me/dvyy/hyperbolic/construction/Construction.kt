package me.dvyy.hyperbolic.construction

import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.mutate
import kotlinx.collections.immutable.persistentMapOf
import me.dvyy.hyperbolic.HyperbolicPoint
import kotlin.jvm.JvmInline

/**
 * Immutable snapshot of a [Construction], cheap to keep around for undo since edits share structure.
 * Shapes are ordered by creation, which is also their draw order.
 */
data class ConstructionState(
    val shapes: PersistentMap<ShapeHandle, Entry> = persistentMapOf(),
    val nextId: Int = 0,
    val nextPoint: Char = 'A',
    val nextTriangle: Char = 'a',
) {
    data class Entry(val name: String, val shape: Constructed)
}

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

    val primitives = mutableListOf<HyperbolicPrimitive>()

    inline fun forEach(block: (handle: ShapeHandle, name: String, constructed: Constructed) -> Unit) {
        for ((handle, entry) in state.shapes) block(handle, entry.name, entry.shape)
    }

    fun nameOf(handle: ShapeHandle): String = state.shapes[handle]?.name ?: "?"

    private fun add(name: String, shape: Constructed): ShapeHandle {
        val handle = ShapeHandle(state.nextId)
        state = state.copy(shapes = state.shapes.put(handle, ConstructionState.Entry(name, shape)), nextId = state.nextId + 1)
        return handle
    }

    fun point(coordinates: HyperbolicPoint = HyperbolicPoint(0f, 0f)): ShapeHandle {
        val name = state.nextPoint
        state = state.copy(nextPoint = name + 1)
        return add(name.toString(), Constructed.Point(coordinates))
    }

    fun triangle(a: ShapeHandle, b: ShapeHandle, c: ShapeHandle): ShapeHandle {
        val name = state.nextTriangle
        state = state.copy(nextTriangle = name + 1)
        return add(name.toString(), Constructed.Triangle(a, b, c))
    }

    operator fun get(handle: ShapeHandle): Constructed? = state.shapes[handle]?.shape

    /** Replaces the shape at [handle], keeping its name. Does nothing if [handle] was removed. */
    operator fun set(handle: ShapeHandle, shape: Constructed) {
        val entry = state.shapes[handle] ?: return
        state = state.copy(shapes = state.shapes.put(handle, entry.copy(shape = shape)))
    }

    fun getPoint(handle: ShapeHandle): HyperbolicPoint? = (get(handle) as? Constructed.Point)?.point
    fun getTriangle(handle: ShapeHandle): HyperbolicPrimitive.Triangle? {
        val item = (get(handle) as? Constructed.Triangle) ?: return null

        val a = getPoint(item.a) ?: return null
        val b = getPoint(item.b) ?: return null
        val c = getPoint(item.c) ?: return null
        return HyperbolicPrimitive.Triangle(a,b,c)
    }

    fun setPoint(handle: ShapeHandle, coordinates: HyperbolicPoint) {
        if (get(handle) is Constructed.Point) set(handle, Constructed.Point(coordinates))
    }
    fun setTriangle(handle: ShapeHandle, coordinates: HyperbolicPrimitive.Triangle) {
        val constructed = get(handle) as? Constructed.Triangle ?: return
        setPoint(constructed.a, coordinates.a)
        setPoint(constructed.b, coordinates.b)
        setPoint(constructed.c, coordinates.c)
    }

    /** Removes [handle] along with every shape that (transitively) depends on it. */
    fun remove(handle: ShapeHandle) {
        val removed = mutableSetOf(handle)
        // Dependencies can point at later shapes (e.g. a slot reassigned by drag-and-drop), so loop until stable
        do {
            val before = removed.size
            for ((other, entry) in state.shapes) {
                if (other !in removed && entry.shape.dependencies().any { it in removed }) removed += other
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
        for ((_, entry) in state.shapes) {
            when (val item = entry.shape) {
                is Constructed.Point -> {
                    primitives.add(HyperbolicPrimitive.Point(item.point))
                }

                is Constructed.Triangle -> {
                    val a = getPoint(item.a) ?: continue
                    val b = getPoint(item.b) ?: continue
                    val c = getPoint(item.c) ?: continue
                    primitives.add(HyperbolicPrimitive.Triangle(a, b, c))
                }
            }
        }
    }
}

sealed interface Constructed {
    /** Shapes this one is constructed from. */
    fun dependencies(): List<ShapeHandle>

    data class Point(val point: HyperbolicPoint) : Constructed {
        override fun dependencies() = emptyList<ShapeHandle>()
    }

    data class Triangle(val a: ShapeHandle, val b: ShapeHandle, val c: ShapeHandle) : Constructed {
        override fun dependencies() = listOf(a, b, c)
    }
}

/** Stable id of a shape in a [Construction]. Ids are never reused, so handles stay valid across undo. */
@JvmInline
value class ShapeHandle(val id: Int)
