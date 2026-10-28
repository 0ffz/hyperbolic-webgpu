package me.dvyy.hyperbolic.model.construction

import kotlinx.collections.immutable.PersistentList
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.Primitive
import kotlin.reflect.KType
import kotlin.reflect.typeOf

object Expressions {
    // Slot types
    fun float(name: String) = slot<Float>(name)

    fun point(name: String) = slot<HyperbolicPoint>(name)

    val freePoint = expression(float("x"), float("y")) { x, y ->
        HyperbolicPoint(x, y)
    }

    val circleWithRadius = expression(point("center"), float("radius")) { center, rad ->
        Primitive.Circle(center, rad)
    }
    val circleThroughPoints = expression(point("center"), point("onCircle")) { center, pointOnCircle ->
        Primitive.Circle(center, center.distanceTo(pointOnCircle))
    }
    val geodesicThroughPoints = expression(point("A"), point("B")) { a, b ->
        Primitive.Geodesic(a, b)
    }

    val triangleFromPoints = expression(point("A"), point("B"), point("C")) { a, b, c ->
        Primitive.Triangle(a, b, c)
    }

    fun <A, R : Primitive> expression(a: Slot<A>, map: (A) -> R): ExpressionType<R> {
        return ExpressionType(listOf(a)) { handles ->
            map(a.evaluate(handles[0]))
        }
    }

    fun <A, B, R : Primitive> expression(a: Slot<A>, b: Slot<B>, map: (A, B) -> R): ExpressionType<R> {
        return ExpressionType(listOf(a, b)) { handles ->
            map(a.evaluate(handles[0]), b.evaluate(handles[1]))
        }
    }

    fun <A, B, C, R : Primitive> expression(a: Slot<A>, b: Slot<B>, c: Slot<C>, map: (A, B, C) -> R): ExpressionType<R> {
        return ExpressionType(listOf(a, b, c)) { handles ->
            map(a.evaluate(handles[0]), b.evaluate(handles[1]), c.evaluate(handles[2]))
        }
    }

//    fun <R> ExpressionType<R>.withData(vararg args: Any)

    context(construction: Construction)
    fun <T> Slot<T>.evaluate(handle: HandleOrInline<*>): T {
        val resolved = construction[handle] ?: error("None")
        if (type.classifier == resolved::class) return resolved as T
        error("Mismatched type")
    }
}

inline fun <reified T> slot(name: String) = Slot<T>(typeOf<T>(), name)
class Slot<T>(val type: KType, val name: String)
class ExpressionType<out R>(val slots: List<Slot<*>>, val evaluate: Construction.(List<HandleOrInline<*>>) -> R)
typealias ExpressionData = PersistentList<HandleOrInline<*>>
