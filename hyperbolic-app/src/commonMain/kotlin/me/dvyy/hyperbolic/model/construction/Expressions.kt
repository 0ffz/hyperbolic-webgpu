package me.dvyy.hyperbolic.model.construction

import korlibs.math.squared
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import me.dvyy.engine.math.times
import me.dvyy.hyperbolic.model.geometry.LorentzMatrix
import me.dvyy.hyperbolic.model.geometry.asHyperbolic
import me.dvyy.hyperbolic.model.geometry.crossL
import me.dvyy.hyperbolic.model.geometry.dotL
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.Primitive
import kotlin.math.acosh
import kotlin.math.cosh
import kotlin.math.sinh
import kotlin.math.sqrt

object Expressions {
    // Slot types
    fun float(name: String) = Parameter<Double>(name)
    fun isomorphism(name: String) = Parameter<Primitive.Isomorphism>(name)

    fun point(name: String) = Parameter<HyperbolicPoint>(name)
    fun geodesic(name: String) = Parameter<Primitive.Geodesic>(name)
    fun shape(name: String) = Parameter<Primitive>(name)
    fun circle(name: String) = Parameter<Primitive.Circle>(name)

    val freePoint = operation(float("x"), float("y")) { x, y ->
        HyperbolicPoint(x, y)
    }

    val circleWithRadius = operation(point("center"), float("radius")) { center, rad ->
        Primitive.Circle(center, rad)
    }
    val circleThroughPoints = operation(point("center"), point("onCircle")) { center, pointOnCircle ->
        Primitive.Circle(center, center.distanceTo(pointOnCircle))
    }
    val geodesicThroughPoints = operation(point("A"), point("B")) { a, b ->
        Primitive.Geodesic(a, b)
    }

    val triangleFromPoints = operation(point("A"), point("B"), point("C")) { a, b, c ->
        Primitive.Triangle(a, b, c)
    }

    val midpoint = operation(point("A"), point("B")) { a, b ->
        // TODO potentially possible to do with more type safety since a,b are positive time-like, which is closed under addition.
        //  The division here is basically normalized time-like but that's also essentially projecting back onto the hyperboloid
        val sum = a.toVector() + b.toVector()
        (sum / sqrt(-(sum dotL sum))).asHyperbolic()
    }

    val transform = operation(float("shift"), float("rot"), float("shift2")) { d1, r, d2 ->
        val transformation = LorentzMatrix.xAxisTranslation(d2) * LorentzMatrix.originRotation(r) * LorentzMatrix.xAxisTranslation(d1)
        Primitive.Isomorphism(transformation)
    }

    val applyTransform = operation(isomorphism("iso"), shape("shape")) { iso, shape ->
        val mat = iso.matrix
        when (shape) {
            is Primitive.Triangle -> {
                val a = mat * shape.a
                val b = mat * shape.b
                val c = mat * shape.c
                Primitive.Triangle(a, b, c)
            }

            is HyperbolicPoint -> mat * shape
            is Primitive.Circle -> shape.copy(center = mat * shape.center)
            else -> error("Unsupported shape")
        }
    }
    val intersection = operation(geodesic("A"), circle("B")) { a, b ->
        //TODO emit two points somehow
        when (a) {
//            is Primitive.Geodesic if b is Primitive.Geodesic -> {
//                val cross = (a.normal cross b.normal)
//                val point = (-cross / sqrt(-cross.dotL(cross))).toHyperbolic()
//                point
//            }
            is Primitive.Geodesic if b is Primitive.Circle -> {
                val coshR = cosh(b.radius)
                val c = b.center
                val n = a.normal
                val s = c.toVector() dotL n
                val cPrime = c.toVector() - (s * n)
                val x = (cPrime / sqrt(1 + s * s))
                val y = x crossL n
                val coshT = coshR / sqrt(1 + b.center.toVector().dotL(a.normal).squared())
                val t = acosh(coshT)
                fun lambda(t: Double) = cosh(t) * x + sinh(t) * y
                val point = lambda(-t).asHyperbolic()
                point
            }

            else -> HyperbolicPoint(0f, 0f)
        }
    }

    fun <A, R : Primitive> operation(a: Parameter<A>, map: (A) -> R): Operation<Parameters.One<A>, R> {
        return Operation(parameters = listOf(a)) { handles ->
            map(a.evaluate(handles[0]))
        }
    }

    fun <A, B, R : Primitive> operation(a: Parameter<A>, b: Parameter<B>, map: (A, B) -> R): Operation<Parameters.Two<A, B>, R> {
        return Operation(parameters = listOf(a, b)) { handles ->
            map(a.evaluate(handles[0]), b.evaluate(handles[1]))
        }
    }

    fun <A, B, C, R : Primitive> operation(a: Parameter<A>, b: Parameter<B>, c: Parameter<C>, map: (A, B, C) -> R): Operation<Parameters.Three<A, B, C>, R> {
        return Operation(parameters = listOf(a, b, c)) { handles ->
            map(a.evaluate(handles[0]), b.evaluate(handles[1]), c.evaluate(handles[2]))
        }
    }

    operator fun <A, R> Operation<Parameters.One<A>, R>.invoke(a: Atom<A>): Expression<Parameters.One<A>, R> {
        return Expression(this, persistentListOf(a))
    }

    operator fun <A, B, R> Operation<Parameters.Two<A, B>, R>.invoke(a: Atom<A>, b: Atom<B>): Expression<Parameters.Two<A, B>, R> {
        return Expression(this, persistentListOf(a, b))
    }

    operator fun <A, B, C, R> Operation<Parameters.Three<A, B, C>, R>.invoke(a: Atom<A>, b: Atom<B>, c: Atom<C>): Expression<Parameters.Three<A, B, C>, R> {
        return Expression(this, persistentListOf(a, b, c))
    }

    context(construction: Construction)
    fun <T> Parameter<T>.evaluate(handle: Atom<*>): T {
        val resolved = construction[handle] ?: error("None")
        //TODO check kind here? error("Mismatched type, exprected ${type.classifier}, got ${resolved::class}")
        return resolved as T
    }

    interface Parameters {
        data class One<A>(val a: Atom<A>) : Parameters

        data class Two<A, B>(val a: Atom<A>, val b: Atom<B>) : Parameters

        data class Three<A, B, C>(val a: Atom<A>, val b: Atom<B>, val c: Atom<C>) : Parameters
    }

}

class Parameter<T>(val name: String)
class Operation<P : Expressions.Parameters, R>(
    val parameters: List<Parameter<*>>,
    val evaluate: Construction.(PersistentList<Atom<*>>) -> R,
)

data class Assignment<R>(
    val handle: Var<R>,
    val name: String,
    val expression: Expression<*, R>,
) {
    context(construction: Construction)
    inline fun forEachArgument(block: (Argument<*>) -> Unit) {
        for (i in expression.type.parameters.indices) {
            val parameter = expression.type.parameters[i] as Parameter<Any?>
            val atom = expression.data[i] as Atom<Any?>
            block(Argument(parameter, atom) { new ->
                construction[handle] = expression.copy(data = expression.data.set(i, new))
            })
        }
    }
}
