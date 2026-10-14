package me.dvyy.hyperbolic.model.construction

import korlibs.math.geom.Matrix3
import me.dvyy.engine.helpers.times
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.Primitive
import me.dvyy.hyperbolic.model.primitive.toHyperbolic

sealed interface Expression<out T: Primitive> {
    /** Shapes this one is constructed from. */
    fun dependencies(): List<PrimitiveHandle<*>>

    context(construction: Construction)
    fun evaluate(): T

    //TODO we need to separate inputs here and place into [block] instead so we can define expressions ahead of time in [Expressions]
    class Expr1<A, R : Primitive>(val a: PrimitiveHandle<A>, val block: (A) -> R) : Expression<R> {
        override fun dependencies(): List<PrimitiveHandle<*>> = listOf(a)

        context(construction: Construction)
        override fun evaluate(): R {
            return block(construction[a])
        }
    }

    class Expr2<A, B, R : Primitive>(val a: PrimitiveHandle<A>, val b: PrimitiveHandle<B>, val block: (A, B) -> R) : Expression<R> {
        override fun dependencies(): List<PrimitiveHandle<*>> = listOf(a, b)

        context(construction: Construction)
        override fun evaluate(): R {
            return block(construction[a], construction[b])
        }
    }

    class Expr3<A, B, C, R : Primitive>(val a: PrimitiveHandle<A>, val b: PrimitiveHandle<B>, val c: PrimitiveHandle<C>, val block: (A, B, C) -> R) : Expression<R> {
        override fun dependencies(): List<PrimitiveHandle<*>> = listOf(a, b, c)

        context(construction: Construction)
        override fun evaluate(): R {
            return block(construction[a], construction[b], construction[c])
        }
    }


    data class Triangle(val a: PrimitiveHandle<HyperbolicPoint>, val b: PrimitiveHandle<HyperbolicPoint>, val c: PrimitiveHandle<HyperbolicPoint>) : Expression<Primitive.Triangle> {
        override fun dependencies() = listOf(a, b, c)

        context(construction: Construction)
        override fun evaluate(): Primitive.Triangle {
            val a = construction[a]
            val b = construction[b]
            val c = construction[c]
            return Primitive.Triangle(a, b, c)
        }
    }

    data class TriangleTransform(val triangle: PrimitiveHandle<Primitive.Triangle>, val transformation: Matrix3) : Expression<Primitive.Triangle> {
        override fun dependencies() = listOf(triangle)

        context(construction: Construction)
        override fun evaluate(): Primitive.Triangle {
            val triangle = construction[triangle]
            val a = (transformation * triangle.a.toVector()).toHyperbolic()
            val b = (transformation * triangle.b.toVector()).toHyperbolic()
            val c = (transformation * triangle.c.toVector()).toHyperbolic()
            return Primitive.Triangle(a, b, c)
        }
    }

    data class FreePoint(val point: HyperbolicPoint) : Expression<HyperbolicPoint> {
        override fun dependencies() = emptyList<PrimitiveHandle<*>>()

        context(construction: Construction)
        override fun evaluate(): HyperbolicPoint {
            return point
        }
    }
}