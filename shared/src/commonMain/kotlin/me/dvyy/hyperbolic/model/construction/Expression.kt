package me.dvyy.hyperbolic.model.construction

import kotlinx.collections.immutable.PersistentList

data class Expression<P : Expressions.Parameters, R>(
    val type: Operation<P, R>,
    val data: PersistentList<Atom<*>>,
) {
    val uses by lazy { data.filterIsInstance<Var<*>>() }

    context(construction: Construction)
    fun evaluate(): R {
        return type.evaluate(construction, data)
    }
}

data class Argument<T>(
    val kind: Kind<T>,
    val parameter: Parameter<T>,
    val atom: Atom<T>,
    val update: (new: Atom<T>) -> Unit,
)

inline fun <T> Argument<*>.ifKind(kind: Kind<T>, block: (Argument<T>) -> Unit) {
    if (this.kind == kind) block(this as Argument<T>)
}

//sealed interface Expression<out T : Primitive> {
//    /** Shapes this one is constructed from. */
//    fun dependencies(): List<ConstructionHandle<*>>
//
//    context(construction: Construction)
//    fun evaluate(): T
//
//    //TODO we need to separate inputs here and place into [block] instead so we can define expressions ahead of time in [Expressions]
//    class Expr1<A, R : Primitive>(val a: ConstructionHandle<A>, val block: (A) -> R) : Expression<R> {
//        override fun dependencies(): List<ConstructionHandle<*>> = listOf(a)
//
//        context(construction: Construction)
//        override fun evaluate(): R {
//            return block(construction[a])
//        }
//    }
//
//    class Expr2<A, B, R : Primitive>(val a: ConstructionHandle<A>, val b: ConstructionHandle<B>, val block: (A, B) -> R) : Expression<R> {
//        override fun dependencies(): List<ConstructionHandle<*>> = listOf(a, b)
//
//        context(construction: Construction)
//        override fun evaluate(): R {
//            return block(construction[a], construction[b])
//        }
//    }
//
//    class Expr3<A, B, C, R : Primitive>(val a: ConstructionHandle<A>, val b: ConstructionHandle<B>, val c: ConstructionHandle<C>, val block: (A, B, C) -> R) : Expression<R> {
//        override fun dependencies(): List<ConstructionHandle<*>> = listOf(a, b, c)
//
//        context(construction: Construction)
//        override fun evaluate(): R {
//            return block(construction[a], construction[b], construction[c])
//        }
//    }
//
//    data class Triangle(val a: ConstructionHandle<HyperbolicPoint>, val b: ConstructionHandle<HyperbolicPoint>, val c: ConstructionHandle<HyperbolicPoint>) : Expression<Primitive.Triangle> {
//        override fun dependencies() = listOf(a, b, c)
//
//        context(construction: Construction)
//        override fun evaluate(): Primitive.Triangle {
//            val a = construction[a]
//            val b = construction[b]
//            val c = construction[c]
//            return Primitive.Triangle(a, b, c)
//        }
//    }
//    data class Circle(val center: ConstructionHandle<HyperbolicPoint>, val radius: Float) : Expression<Primitive.Circle> {
//        override fun dependencies() = listOf(center)
//
//        context(construction: Construction)
//        override fun evaluate(): Primitive.Circle {
//            return Primitive.Circle(construction[center], radius)
//        }
//    }
//    data class GeodesicThroughPoints(val a: ConstructionHandle<HyperbolicPoint>, val b: ConstructionHandle<HyperbolicPoint>) : Expression<Primitive.Geodesic> {
//        override fun dependencies() = listOf(a,b)
//
//        context(construction: Construction)
//        override fun evaluate(): Primitive.Geodesic {
//            return Primitive.Geodesic(construction[a], construction[b])
//        }
//    }
//
//    data class TriangleTransform(
//        val triangle: ConstructionHandle<Primitive.Triangle>,
//        val rotation: Float,
//        val boost: Float,
//        val invRotation: Float,
//    ) : Expression<Primitive.Triangle> {
//        override fun dependencies() = listOf(triangle)
//        val transformation: LorentzMatrix = LorentzMatrix.originRotation(invRotation) * LorentzMatrix.xAxisTranslation(boost) * LorentzMatrix.originRotation(rotation)
//
//        context(construction: Construction)
//        override fun evaluate(): Primitive.Triangle {
//            val triangle = construction[triangle]
//            val a = transformation * triangle.a
//            val b = transformation * triangle.b
//            val c = transformation * triangle.c
//            return Primitive.Triangle(a, b, c)
//        }
//    }
//
//    data class FreePoint(val point: HyperbolicPoint) : Expression<HyperbolicPoint> {
//        override fun dependencies() = emptyList<ConstructionHandle<*>>()
//
//        context(construction: Construction)
//        override fun evaluate(): HyperbolicPoint {
//            return point
//        }
//    }
//}