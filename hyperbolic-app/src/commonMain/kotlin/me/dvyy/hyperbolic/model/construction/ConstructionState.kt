package me.dvyy.hyperbolic.model.construction

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.mutate
import kotlinx.collections.immutable.persistentListOf

/**
 * Immutable snapshot of a [Construction], cheap to keep around for undo since edits share structure.
 * Shapes are ordered by creation, which is also their draw order.
 */
data class ConstructionState(
    val cells: PersistentList<CodeCell> = persistentListOf(),
    val nextCellId: Int = 0,
    val nextPoint: Char = 'A',
    val nextTriangle: Char = 'a',
)