package me.dvyy.hyperbolic.model.construction

import me.dvyy.hyperbolic.model.geometry.LorentzMatrix
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.Primitive

sealed interface Expression<out T : Primitive> {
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
    data class Circle(val center: PrimitiveHandle<HyperbolicPoint>, val radius: Float) : Expression<Primitive.Circle> {
        override fun dependencies() = listOf(center)

        context(construction: Construction)
        override fun evaluate(): Primitive.Circle {
            return Primitive.Circle(construction[center], radius)
        }
    }
    data class GeodesicThroughPoints(val a: PrimitiveHandle<HyperbolicPoint>, val b: PrimitiveHandle<HyperbolicPoint>) : Expression<Primitive.Geodesic> {
        override fun dependencies() = listOf(a,b)

        context(construction: Construction)
        override fun evaluate(): Primitive.Geodesic {
            return Primitive.Geodesic(construction[a], construction[b])
        }
    }

    data class TriangleTransform(
        val triangle: PrimitiveHandle<Primitive.Triangle>,
        val rotation: Float,
        val boost: Float,
        val invRotation: Float,
    ) : Expression<Primitive.Triangle> {
        override fun dependencies() = listOf(triangle)
        val transformation: LorentzMatrix = LorentzMatrix.originRotation(invRotation) * LorentzMatrix.xAxisTranslation(boost) * LorentzMatrix.originRotation(rotation)

        context(construction: Construction)
        override fun evaluate(): Primitive.Triangle {
            val triangle = construction[triangle]
            val a = transformation * triangle.a
            val b = transformation * triangle.b
            val c = transformation * triangle.c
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