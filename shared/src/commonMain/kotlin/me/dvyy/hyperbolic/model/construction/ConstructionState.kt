package me.dvyy.hyperbolic.model.construction

import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf

/**
 * Immutable snapshot of a [Construction], cheap to keep around for undo since edits share structure.
 * Shapes are ordered by creation, which is also their draw order.
 */
data class ConstructionState(
    val expressions: PersistentMap<Var<*>, Assignment<*>> = persistentMapOf(),
    val nextId: Int = 0,
    val nextPoint: Char = 'A',
    val nextTriangle: Char = 'a',
) {
//    inline fun <T> plus(block: (handle: ConstructionHandle<T>) -> Expression<T>): ConstructionState {
//        TODO()
//    }
}