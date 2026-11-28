package me.dvyy.hyperbolic.model.construction

import androidx.collection.IntIntMap
import androidx.collection.intIntMapOf
import androidx.collection.mutableIntIntMapOf
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.mutate
import kotlinx.collections.immutable.persistentListOf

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