package me.dvyy.hyperbolic.model.construction

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import me.dvyy.hyperbolic.model.construction.Construction.VariableRef
import me.dvyy.hyperbolic.model.primitive.Primitive

/**
 * Immutable snapshot of a [Construction], cheap to keep around for undo since edits share structure.
 * Shapes are ordered by creation, which is also their draw order.
 */
data class ConstructionState(
    val cells: PersistentList<CodeCell> = persistentListOf(),
    val nextCellId: Int = 0,
    val nextPoint: Char = 'A',
    val nextTriangle: Char = 'a',
) {
    val declarations = cells.mapNotNull { cell ->
        cell.declaration?.let { it.name.lexeme to VariableRef(cell, it) }
    }.toMap()
}