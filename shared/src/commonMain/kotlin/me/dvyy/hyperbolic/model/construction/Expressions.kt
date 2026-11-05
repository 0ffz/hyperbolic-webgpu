package me.dvyy.hyperbolic.model.construction

import korlibs.math.geom.times
import korlibs.math.squared
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import me.dvyy.hyperbolic.model.geometry.asHyperbolic
import me.dvyy.hyperbolic.model.geometry.crossL
import me.dvyy.hyperbolic.model.geometry.dotL
import me.dvyy.hyperbolic.model.geometry.times
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.Primitive
import kotlin.math.acosh
import kotlin.math.cosh
import kotlin.math.sinh
import kotlin.math.sqrt

object Expressions {
    // Slot types
    fun float(name: String) = Parameter(Kind.Real, name)

    fun point(name: String) = Parameter(Kind.Point, name)
    fun geodesic(name: String) = Parameter(Kind.Geodesic, name)
    fun circle(name: String) = Parameter(Kind.Circle, name)

    val freePoint = operation(float("x"), float("y"), Kind.Point) { x, y ->
        HyperbolicPoint(x, y)
    }

    val circleWithRadius = operation(point("center"), float("radius"), Kind.Circle) { center, rad ->
        Primitive.Circle(center, rad)
    }
    val circleThroughPoints = operation(point("center"), point("onCircle"), Kind.Circle) { center, pointOnCircle ->
        Primitive.Circle(center, center.distanceTo(pointOnCircle))
    }
    val geodesicThroughPoints = operation(point("A"), point("B"), Kind.Geodesic) { a, b ->
        Primitive.Geodesic(a, b)
    }

    val triangleFromPoints = operation(point("A"), point("B"), point("C"), Kind.Triangle) { a, b, c ->
        Primitive.Triangle(a, b, c)
    }

    val midpoint = operation(point("A"), point("B"), Kind.Point) { a, b ->
        // TODO potentially possible to do with more type safety since a,b are positive time-like, which is closed under addition.
        //  The division here is basically normalized time-like but that's also essentially projecting back onto the hyperboloid
        val sum = a.toVector() + b.toVector()
        (sum / sqrt(-(sum dotL sum))).asHyperbolic()
    }

    val intersection = operation(geodesic("A"), circle("B"), Kind.Shape) { a, b ->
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

    fun <A, R : Primitive> operation(a: Parameter<A>, kind: Kind<R>, map: (A) -> R): Operation<Parameters.One<A>, R> {
        return Operation(kind, parameters = listOf(a)) { handles ->
            map(a.evaluate(handles[0]))
        }
    }

    fun <A, B, R : Primitive> operation(a: Parameter<A>, b: Parameter<B>, kind: Kind<R>, map: (A, B) -> R): Operation<Parameters.Two<A, B>, R> {
        return Operation(kind, parameters = listOf(a, b)) { handles ->
            map(a.evaluate(handles[0]), b.evaluate(handles[1]))
        }
    }

    fun <A, B, C, R : Primitive> operation(a: Parameter<A>, b: Parameter<B>, c: Parameter<C>, kind: Kind<R>, map: (A, B, C) -> R): Operation<Parameters.Three<A, B, C>, R> {
        return Operation(kind, parameters = listOf(a, b, c)) { handles ->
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
        this.kind //TODO check kind here? error("Mismatched type, exprected ${type.classifier}, got ${resolved::class}")
        return resolved as T
    }

    interface Parameters {
        data class One<A>(val a: Atom<A>) : Parameters

        data class Two<A, B>(val a: Atom<A>, val b: Atom<B>) : Parameters

        data class Three<A, B, C>(val a: Atom<A>, val b: Atom<B>, val c: Atom<C>) : Parameters
    }

}

class Parameter<T>(val kind: Kind<T>, val name: String)
class Operation<P : Expressions.Parameters, R>(
    val returnKind: Kind<R>,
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
            val kind = parameter.kind
            val atom = expression.data[i] as Atom<Any?>
            block(Argument(kind, parameter, atom) { new ->
                if (new.kind == atom.kind) construction[handle] = expression.copy(data = expression.data.set(i, new))
            })
        }
    }
}
