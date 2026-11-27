package me.dvyy.hyperbolic.model.construction

import androidx.collection.ObjectList
import androidx.collection.mutableObjectListOf
import me.dvyy.engine.math.times
import me.dvyy.hyperbolic.algebra.Interpreter
import me.dvyy.hyperbolic.algebra.nativeLoxCallable
import me.dvyy.hyperbolic.model.geometry.LorentzMatrix
import me.dvyy.hyperbolic.model.geometry.asHyperbolic
import me.dvyy.hyperbolic.model.geometry.crossL
import me.dvyy.hyperbolic.model.geometry.dotL
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.Primitive
import me.dvyy.hyperbolic.model.primitive.isometry
import kotlin.math.*

data class EvaluatedConstruction(
    val state: ConstructionState,
) {
    val interpreter = Interpreter().apply {
        globals.apply {
            define("line", nativeLoxCallable(2) {
                Primitive.Geodesic((it[0] as HyperbolicPoint), (it[1] as HyperbolicPoint))
            })
            define("midpoint", nativeLoxCallable(2) {
                val a = it[0] as HyperbolicPoint
                val b = it[1] as HyperbolicPoint
                val sum = a.toVector() + b.toVector()
                (sum / sqrt(-(sum dotL sum))).asHyperbolic()
            })
            define("triangle", nativeLoxCallable(3) {
                val a = it[0] as HyperbolicPoint
                val b = it[1] as HyperbolicPoint
                val c = it[2] as HyperbolicPoint
                Primitive.Triangle(a, b, c)
            })
            define("circle", nativeLoxCallable(2) {
                val center = it[0] as HyperbolicPoint
                val rad = it[1] as Double
                Primitive.Circle(center, rad)
            })
            define("boost", nativeLoxCallable(1) {
                val length = it[0] as Double
                LorentzMatrix.xAxisTranslation(length)
            })
            define("mul", nativeLoxCallable(2) {
                val transform = it[0] as LorentzMatrix
                val shape = it[1] as Primitive
                transform * shape
            })
            define("dist", nativeLoxCallable(2) {
                val a = it[0] as HyperbolicPoint
                val b = it[1] as HyperbolicPoint
                a.distanceTo(b)
            })
            define("intersect", nativeLoxCallable(2) {
                val a = it[0]
                val b = it[1]
                when {
                    a is Primitive.Geodesic && b is Primitive.Geodesic -> {
                        val cross = (a.normal crossL b.normal)
                        val point = (-cross / sqrt(-cross.dotL(cross))).asHyperbolic()
                        point
                    }

                    a is Primitive.Geodesic && b is Primitive.Circle -> {
                        val coshR = cosh(b.radius)
                        val c = b.center
                        val n = a.normal
                        val s = c.toVector() dotL n
                        val cPrime = c.toVector() - (s * n)
                        val x = (cPrime / sqrt(1 + s * s))
                        val y = x crossL n
                        val coshT = coshR / sqrt(1 + b.center.toVector().dotL(a.normal).pow(2))
                        val t = acosh(coshT)
                        fun lambda(t: Double) = cosh(t) * x + sinh(t) * y
                        val point1 = lambda(-t).asHyperbolic()
                        val point2 = lambda(t).asHyperbolic()
                        listOf(point1, point2)
                    }

                    else -> error("Unsupported types")
                }
            })
            define("reflect", nativeLoxCallable(2) {
                val line = it[0] as Primitive.Geodesic
                val shape = it[1] as Primitive
                fun reflect(line: Primitive.Geodesic, point: HyperbolicPoint): HyperbolicPoint {
                    val dot = point.toVector().dotL(line.normal)
                    return (point.toVector() - 2 * dot * line.normal).asHyperbolic()
                }
                isometry(shape) { reflect(line, it) }
            })
        }
    }


    val resolver = Resolver(interpreter).apply {
        state.cells.forEach { resolve(it) }
    }
    val results: ObjectList<EvaluatedCell>

    data class DisplayedPrimitive(val primitive: Primitive, val renderOptions: RenderOptions, val name: String)

    val primitives: ObjectList<DisplayedPrimitive>

    init {
        val results = mutableObjectListOf<EvaluatedCell>()
        val primitives = mutableObjectListOf<DisplayedPrimitive>()
        state.cells.forEach {
            val evaluated = interpreter.interpretCell(it)
            results += evaluated
            val result = evaluated.result
            if (result is CellResult.Assignments) {
                result.assignments.forEach { assignment ->
                    if (assignment.value is Primitive) {
                        primitives += DisplayedPrimitive(assignment.value, evaluated.cell.render, assignment.name.lexeme)
                    }
                }
            }
        }
        this.results = results
        this.primitives = primitives
    }
    val globalNames = (interpreter.globals.getAll().map { it.key })
}
