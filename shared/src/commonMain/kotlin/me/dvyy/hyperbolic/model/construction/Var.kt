package me.dvyy.hyperbolic.model.construction

import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.Primitive

/** Stable id of a shape in a [Construction]. Ids are never reused, so handles stay valid across undo. */
data class Var<T>(val id: Int, override val kind: Kind<T>) : Atom<T>

data class Literal<T>(val value: T, override val kind: Kind<T>) : Atom<T>

val Double.lit get() = Literal(this, Kind.Real)
val Float.lit get() = Literal(this.toDouble(), Kind.Real)

sealed interface Atom<T> {
    val kind: Kind<T>
}

sealed class Kind<T> {
    data object Real : Kind<Double>()
    data object Point : Kind<HyperbolicPoint>()
    data object Circle : Kind<Primitive.Circle>()
    data object Geodesic : Kind<Primitive.Geodesic>()
    data object Triangle : Kind<Primitive.Triangle>()

    data object Shape : Kind<Primitive>()
}