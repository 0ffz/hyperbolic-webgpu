package me.dvyy.hyperbolic.model.construction

import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.Primitive

object Expressions {
    val triangle = expr3 { a: HyperbolicPoint, b: HyperbolicPoint, c: HyperbolicPoint ->
        Primitive.Triangle(a, b, c)
    }

    fun <A, R : Primitive> expr1(map: (A) -> R) {

    }

    fun <A, B, R : Primitive> expr2(map: (A, B) -> R): Expression.Expr2<A, B, R> {
        TODO()
    }

    fun <A, B, C, R : Primitive> expr3(map: (A, B, C) -> R): Expression.Expr3<A, B, C, R> {
        TODO()
    }
}