package me.dvyy.hyperbolic.construction

import korlibs.math.geom.Matrix3
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.mutate
import kotlinx.collections.immutable.persistentMapOf
import me.dvyy.engine.helpers.times
import me.dvyy.hyperbolic.construction.Primitive.Triangle
import kotlin.jvm.JvmInline

/**
 * Immutable snapshot of a [Construction], cheap to keep around for undo since edits share structure.
 * Shapes are ordered by creation, which is also their draw order.
 */
data class ConstructionState(
    val shapes: PersistentMap<ShapeHandle<*>, Entry> = persistentMapOf(),
    val nextId: Int = 0,
    val nextPoint: Char = 'A',
    val nextTriangle: Char = 'a',
) {

    data class Entry(val name: String, val expression: Expression<*>)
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

    val primitives = mutableListOf<Primitive>()

    inline fun <reified T : Primitive> forEach(block: (handle: ShapeHandle<T>, name: String, constructed: T) -> Unit) {
        for ((handle, entry) in state.shapes) {
            val primitive = get(handle)
            if (primitive is T) {
                block(handle as ShapeHandle<T>, entry.name, primitive)
            }
        }
    }

    fun nameOf(handle: ShapeHandle<*>): String = state.shapes[handle]?.name ?: "?"

    fun <T : Primitive> add(name: String, shape: Expression<T>): ShapeHandle<T> {
        val handle = ShapeHandle<T>(state.nextId)
        state = state.copy(shapes = state.shapes.put(handle, ConstructionState.Entry(name, shape)), nextId = state.nextId + 1)
        return handle
    }

    fun freePoint(coordinates: HyperbolicPoint = HyperbolicPoint(0f, 0f)): ShapeHandle<HyperbolicPoint> {
        val name = state.nextPoint
        state = state.copy(nextPoint = name + 1)
        return add(name.toString(), Expression.FreePoint(coordinates))
    }

    fun triangle(a: ShapeHandle<HyperbolicPoint>, b: ShapeHandle<HyperbolicPoint>, c: ShapeHandle<HyperbolicPoint>): ShapeHandle<Triangle> {
        val name = state.nextTriangle
        state = state.copy(nextTriangle = name + 1)
        return add(name.toString(), Expression.Triangle(a, b, c))
    }

    operator fun <T> get(handle: ShapeHandle<T>): T = state.shapes[handle]?.expression?.evaluate() as T

    operator fun set(handle: ShapeHandle<HyperbolicPoint>, point: HyperbolicPoint) {
        val entry = state.shapes[handle] ?: return
        state = state.copy(shapes = state.shapes.put(handle, entry.copy(expression = Expression.FreePoint(point))))
    }

    operator fun set(handle: ShapeHandle<Triangle>, triangle: Expression.Triangle) {
        val entry = state.shapes[handle] ?: return
//        set(ref.a, triangle.a)
//        set(ref.b, triangle.b)
//        set(ref.c, triangle.c)
        state = state.copy(shapes = state.shapes.put(handle, entry.copy(expression = triangle)))
    }

    /** Removes [handle] along with every shape that (transitively) depends on it. */
    fun <T : Primitive> remove(handle: ShapeHandle<T>) {
        val removed = mutableSetOf<ShapeHandle<*>>(handle)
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
        for ((_, entry) in state.shapes) {
            val primitive = entry.expression.evaluate()
            primitives.add(primitive)
        }
    }

    fun <T: Primitive> expressionFor(handle: ShapeHandle<T>): Expression<T> {
        return state.shapes[handle]?.expression as Expression<T>
    }

//    val freePoint = expr2({ a: Variable, b: Variable ->
//        HyperbolicPoint(a.value.toFloat(), b.value.toFloat())
//    })

    fun applyTransform(rootHandle: ShapeHandle<*>, original: ConstructionState, lorentzMatrix: Matrix3) {
        val visited = mutableSetOf<ShapeHandle<*>>()
        val leaves = mutableSetOf<ShapeHandle<HyperbolicPoint>>()

        // Collect all free points, we call them "leaves" here
        fun collectLeaves(handle: ShapeHandle<*>) {
            if (visited.contains(handle)) return
            visited.add(handle)
            val shape = state.shapes[handle]?.expression ?: return
            if (shape is Expression.FreePoint) {
                leaves.add(handle as ShapeHandle<HyperbolicPoint>)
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

object Expressions {

//    fun <A, R : Primitive> expr1(map: (A) -> R) {
//
//    }
//
//    fun <A, B, R : Primitive> expr2(map: (A, B) -> R): Expression.Expr2<A, B, R> {
//        Expression.Expr1()
//    }
//
//    fun <A, B, C, R : Primitive> expr3(map: (A, B, C) -> R): Expression.Expr3<A, B, C, R> {
//
//    }
}
sealed interface Expression<out T: Primitive> {
    /** Shapes this one is constructed from. */
    fun dependencies(): List<ShapeHandle<*>>

    context(construction: Construction)
    fun evaluate(): T

    //TODO we need to separate inputs here and place into [block] instead so we can define expressions ahead of time in [Expressions]
    class Expr1<A, R : Primitive>(val a: ShapeHandle<A>, val block: (A) -> R) : Expression<R> {
        override fun dependencies(): List<ShapeHandle<*>> = listOf(a)

        context(construction: Construction)
        override fun evaluate(): R {
            return block(construction[a])
        }
    }

    class Expr2<A, B, R : Primitive>(val a: ShapeHandle<A>, val b: ShapeHandle<B>, val block: (A, B) -> R) : Expression<R> {
        override fun dependencies(): List<ShapeHandle<*>> = listOf(a, b)

        context(construction: Construction)
        override fun evaluate(): R {
            return block(construction[a], construction[b])
        }
    }

    class Expr3<A, B, C, R : Primitive>(val a: ShapeHandle<A>, val b: ShapeHandle<B>, val c: ShapeHandle<C>, val block: (A, B, C) -> R) : Expression<R> {
        override fun dependencies(): List<ShapeHandle<*>> = listOf(a, b)

        context(construction: Construction)
        override fun evaluate(): R {
            return block(construction[a], construction[b], construction[c])
        }
    }


    data class Triangle(val a: ShapeHandle<HyperbolicPoint>, val b: ShapeHandle<HyperbolicPoint>, val c: ShapeHandle<HyperbolicPoint>) : Expression<Primitive.Triangle> {
        override fun dependencies() = listOf(a, b, c)

        context(construction: Construction)
        override fun evaluate(): Primitive.Triangle {
            val a = construction[a]
            val b = construction[b]
            val c = construction[c]
            return Triangle(a, b, c)
        }
    }

    data class TriangleTransform(val triangle: ShapeHandle<Primitive.Triangle>, val transformation: Matrix3) : Expression<Primitive.Triangle> {
        override fun dependencies() = listOf(triangle)

        context(construction: Construction)
        override fun evaluate(): Primitive.Triangle {
            val triangle = construction[triangle]
            val a = (transformation * triangle.a.toVector()).toHyperbolic()
            val b = (transformation * triangle.b.toVector()).toHyperbolic()
            val c = (transformation * triangle.c.toVector()).toHyperbolic()
            return Triangle(a, b, c)
        }
    }

    data class FreePoint(val point: HyperbolicPoint) : Expression<HyperbolicPoint> {
        override fun dependencies() = emptyList<ShapeHandle<*>>()

        context(construction: Construction)
        override fun evaluate(): HyperbolicPoint {
            return point
        }
    }
}

/** Represents an operation that is invertible, i.e. it's a bijection and given an output we can get back unique inputs that. */
interface Bijection<T : Bijection<T>> {
    fun set(new: T)
}

/** Stable id of a shape in a [Construction]. Ids are never reused, so handles stay valid across undo. */
@JvmInline
value class ShapeHandle<T>(val id: Int)
