package me.dvyy.hyperbolic.model.construction

import androidx.collection.IntIntMap
import androidx.collection.intIntMapOf
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf

/**
 * Immutable snapshot of a [Construction], cheap to keep around for undo since edits share structure.
 * Shapes are ordered by creation, which is also their draw order.
 */
data class ConstructionState(
    val cells: PersistentList<Cell> = persistentListOf(),
    val idToIndex: IntIntMap = intIntMapOf(),
    val nextCellId: Int = 0,
    val nextPoint: Char = 'A',
    val nextTriangle: Char = 'a',
) {
    operator fun get(id: Int) = cells[idToIndex[id]]
    operator fun set(id: Int, value: Cell) = cells.set(idToIndex[id], value)
}