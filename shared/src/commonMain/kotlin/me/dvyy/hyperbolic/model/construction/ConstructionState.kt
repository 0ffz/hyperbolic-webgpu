package me.dvyy.hyperbolic.model.construction

import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf

/**
 * Immutable snapshot of a [Construction], cheap to keep around for undo since edits share structure.
 * Shapes are ordered by creation, which is also their draw order.
 */
data class ConstructionState(
    val shapes: PersistentMap<PrimitiveHandle<*>, Entry> = persistentMapOf(),
    val nextId: Int = 0,
    val nextPoint: Char = 'A',
    val nextTriangle: Char = 'a',
) {

    data class Entry(val name: String, val expression: Expression<*>)
}