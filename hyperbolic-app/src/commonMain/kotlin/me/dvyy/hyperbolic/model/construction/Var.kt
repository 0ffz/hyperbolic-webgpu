package me.dvyy.hyperbolic.model.construction

/** Stable id of a shape in a [Construction]. Ids are never reused, so handles stay valid across undo. */
data class Var<T>(val id: Int) : Atom<T>

sealed interface Atom<out T>