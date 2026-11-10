package me.dvyy.hyperbolic.model.construction

import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.Primitive

/** Stable id of a shape in a [Construction]. Ids are never reused, so handles stay valid across undo. */
data class Var<T>(val id: Int) : Atom<T>

data class Literal<T>(val value: T) : Atom<T>

val Double.lit get() = Literal(this)
val Float.lit get() = Literal(this.toDouble())

sealed interface Atom<out T>