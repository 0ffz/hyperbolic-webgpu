package me.dvyy.hyperbolic.model.construction

import androidx.collection.IntIntMap
import androidx.collection.intIntMapOf
import androidx.collection.mutableIntIntMapOf
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.mutate
import kotlinx.collections.immutable.persistentListOf
import me.dvyy.hyperbolic.algebra.Stmt

/**
 * Immutable list of cells that can also be looked up by [Cell.id].
 * The extra indirection mostly just lets us avoid reallocating [Cell] objects any time a cell is removed or moved around,
 * plus it keeps references a bit more stable since ids are never reused.
 *
 * Internally stores id -> list index in an [IntIntMap].
 */
class CellList private constructor(
    private val list: PersistentList<Cell>,
    private val idToIndex: IntIntMap,
) : List<Cell> by list {
    private constructor(list: PersistentList<Cell>) : this(list, indexById(list))

    fun indexOf(id: Int): Int = idToIndex.getOrDefault(id, -1)

    /** Cell with the given [Cell.id], or null if there is none. */
    fun byId(id: Int): Cell? = indexOf(id).let { if (it == -1) null else list[it] }

    /** Replaces the cell with [value]'s id, keeping its position. Returns this list unchanged if no such cell exists. */
    fun update(value: Cell): CellList {
        val index = indexOf(value.id)
        if (index == -1) return this
        return CellList(list.set(index, value), idToIndex)
    }

    fun add(cells: Iterable<Cell>): CellList = CellList(list.mutate { it.addAll(cells) })

    fun remove(id: Int): CellList {
        val index = indexOf(id)
        if (index == -1) return this
        return CellList(list.removeAt(index))
    }

    /** Gets the first unused uppercase letter for variable declarations. */
    fun nextPointName(): String = firstFreeLetters('A'..'Z', 1).first()

    /** Gets the first [n] unused uppercase letters for variable declarations. */
    fun nextPointNames(n: Int): List<String> = firstFreeLetters('A'..'Z', n)

    /** Gets the first unused lowercase letter for variable declarations. */
    fun nextShapeName(): String = firstFreeLetters('a'..'z', 1).first()

    /** Gets the first [n] unused lowercase letters for variable declarations. */
    fun nextShapeNames(n: Int): List<String> = firstFreeLetters('a'..'z', n)

    /** First [n] letters in [letters] not declared by any cell, padded with the range's last letter if they run out. */
    // TODO better naming scheme once single letters run out (e.g. A1, A2... or primes)
    private fun firstFreeLetters(letters: CharRange, n: Int): List<String> {
        val used = buildSet {
            list.forEach { cell ->
                (cell.stmt as? Stmt.Var)?.names?.forEach { add(it.lexeme) }
            }
        }
        val free = letters.asSequence().map { it.toString() }.filter { it !in used }.take(n).toList()
        return free + List(n - free.size) { letters.last.toString() }
    }

    /**
     * Moves the cell with [id] so it ends up at [index] in the resulting list (clamped to its bounds), shifting the
     * cells in between by one. Returns this list unchanged if no such cell exists.
     */
    fun move(id: Int, index: Int): CellList {
        val from = indexOf(id)
        if (from == -1) return this
        val to = index.coerceIn(0, list.lastIndex)
        if (from == to) return this
        val cell = list[from]
        return CellList(list.mutate {
            it.removeAt(from)
            it.add(to, cell)
        })
    }

    // The map is derived from the list, so only the list takes part in equality
    override fun equals(other: Any?) = other is CellList && other.list == list
    override fun hashCode() = list.hashCode()
    override fun toString() = list.toString()

    companion object {
        val Empty = CellList(persistentListOf(), intIntMapOf())

        private fun indexById(list: List<Cell>): IntIntMap {
            val map = mutableIntIntMapOf()
            list.forEachIndexed { index, cell -> map[cell.id] = index }
            return map
        }
    }
}