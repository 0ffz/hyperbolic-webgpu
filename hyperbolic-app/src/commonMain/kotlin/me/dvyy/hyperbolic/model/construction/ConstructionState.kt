package me.dvyy.hyperbolic.model.construction

/**
 * Immutable snapshot of a [Construction], cheap to keep around for undo since edits share structure.
 * Shapes are ordered by creation, which is also their draw order.
 */
data class ConstructionState(
    val cells: CellList = CellList.Empty,
    val nextCellId: Int = 0,
    val nextPoint: Char = 'A',
    val nextTriangle: Char = 'a',
) {
    /** Cell with the given [Cell.id], or null if there is none. */
    operator fun get(id: Int): Cell? = cells.byId(id)
}

