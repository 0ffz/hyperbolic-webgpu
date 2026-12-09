package me.dvyy.hyperbolic.model.construction

import androidx.collection.ObjectList
import androidx.collection.mutableObjectListOf
import me.dvyy.engine.math.times
import me.dvyy.hyperbolic.algebra.Interpreter
import me.dvyy.hyperbolic.algebra.constructionFunction
import me.dvyy.hyperbolic.model.geometry.asHyperbolic
import me.dvyy.hyperbolic.model.geometry.crossL
import me.dvyy.hyperbolic.model.geometry.dotL
import me.dvyy.hyperbolic.model.primitive.*
import kotlin.math.*

data class EvaluatedConstruction(
    val state: ConstructionState,
) {
    val interpreter = Interpreter().apply {
        globals.apply {
            define("line", constructionFunction(2) {
                Geodesic(it[0] as HyperbolicPoint, it[1] as HyperbolicPoint)
            })
            define("lineSegment", constructionFunction(2) {
                LineSegment(it[0] as HyperbolicPoint, it[1] as HyperbolicPoint)
            })
            define("midpoint", constructionFunction(2) {
                val a = it[0] as HyperbolicPoint
                val b = it[1] as HyperbolicPoint
                val sum = a.toVector() + b.toVector()
                (sum / sqrt(-(sum dotL sum))).asHyperbolic()
            })
            define("triangle", constructionFunction(3) {
                val a = it[0] as HyperbolicPoint
                val b = it[1] as HyperbolicPoint
                val c = it[2] as HyperbolicPoint
                Triangle(a, b, c)
            })
            //TODO returning null shouldn't just ignore the points as not dependant but instead ensure that the evaluation before and after is the same
            // (ex. a circle might only depend on point a for its center but depend on a, b for distance, which would cause distance to change
            define("circle", constructionFunction(2/*, { target, index, _ -> target.takeIf { index == 0 } }*/) {
                val center = it[0] as HyperbolicPoint
                val rad = it[1] as Double
                Circle(center, rad)
            })
            define("translate", constructionFunction(2) {
                val line = it[0] as Geodesic
                val dist = it[1] as Double
                LorentzMatrix.translation(line, dist)
            })
            define("translateX", constructionFunction(1) {
                val dist = it[0] as Double
                LorentzMatrix.xAxisTranslation(dist)
            })
            define("translateY", constructionFunction(1) {
                val dist = it[0] as Double
                LorentzMatrix.yAxisTranslation(dist)
            })
            //TODO when using * operator this doesn't correctly stop drags for a line with a boosted point
            define("mul", constructionFunction(2, { target, index, arguments ->
                val m = arguments[0] as LorentzMatrix
                if (index == 1) m.inverse() * target * m else null
            }) {
                val transform = it[0] as LorentzMatrix
                val shape = it[1] as HyperbolicShape
                transform * shape
            })
            define("dist", constructionFunction(2) {
                val a = it[0] as HyperbolicPoint
                val b = it[1] as HyperbolicPoint
                a.distanceTo(b)
            })
            define("area", constructionFunction(1) {
                val a = it[0] as HyperbolicShape
                a.area
            })
            define("angle", constructionFunction(3) {
                val a = it[0] as HyperbolicPoint
                val b = it[1] as HyperbolicPoint
                val c = it[2] as HyperbolicPoint
                angle(a, b, c)
            })
            define("closest", constructionFunction(2) {
                val a = it[0] as HyperbolicPoint
                val b = it[1] as HyperbolicShape
                b.closestPoint(a)
            })
            define("intersect", constructionFunction(2) {
                val a = it[0] as HyperbolicShape
                val b = it[1] as HyperbolicShape
                intersect(a, b)
            })
            define("tiling", constructionFunction(4) {
                val p = it[0] as Double
                val q = it[1] as Double
                val r = it[2] as Double
                Primitive.Tiling(p.toInt(), q.toInt(), r.toInt())
            })
            define("reflect", constructionFunction(2, { target, index, arguments ->
                val line = arguments[0] as Geodesic
                // Reflect matrix, only pass to shape parameter (i.e. line being reflected against should not move)
                if (index == 1) target.reflectedAcross(line) else null
            }) {
                val line = it[0] as Geodesic
                val shape = it[1] as HyperbolicShape
                fun reflect(line: Geodesic, point: HyperbolicPoint): HyperbolicPoint {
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
    val primitives: ObjectList<DisplayedPrimitive<*>>
    val primitivesByName: Map<String, DisplayedPrimitive<*>>

    init {
        results = mutableObjectListOf()
        primitives = mutableObjectListOf()
        state.cells.forEach {
            val evaluated = interpreter.interpretCell(it)
            results += evaluated
            val result = evaluated.result
            if (result is CellResult.Assignments) {
                result.assignments.forEach { assignment ->
                    if (assignment.value is Primitive) {
                        primitives += DisplayedPrimitive(assignment.name.lexeme, assignment.value, evaluated.cell.render)
                    }
                }
            }
        }
        primitivesByName = primitives.asList().associateBy { it.name }
    }

    val globalNames = interpreter.globals.getAll().map { it.key }
}


//TODO all our main shapes can be thought of as planes cutting through the hyperboloid, we should be able to simplify this to one general approach finding the plane intersection
fun intersect(a: HyperbolicShape, b: HyperbolicShape): Any {
    return when {
        a is Geodesic && b is Geodesic -> {
            val cross = (a.normal crossL b.normal)
            // ±cross both span the intersection line; pick the upper sheet (t > 0) so argument order doesn't matter
            val sign = if (cross.z < 0) -1.0 else 1.0
            (sign * cross / sqrt(-cross.dotL(cross))).asHyperbolic()
        }

        a is Geodesic && b is Circle -> {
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
        //TODO llm generated, remove once we implement plane intersection method
        a is Circle && b is Circle -> {
            // Temporary approach via the triangle (centerA, centerB, p) for an intersection point p:
            // its sides are rA, rB and d = dist(centerA, centerB), so the hyperbolic law of cosines gives
            // the angle θ at centerA between the direction to centerB and the direction to p.
            val cA = a.center.toVector()
            val rA = a.radius
            val rB = b.radius
            val d = a.center.distanceTo(b.center)
            val cosTheta = (cosh(rA) * cosh(d) - cosh(rB)) / (sinh(rA) * sinh(d))
            // NaN when the circles don't meet (|cosTheta| > 1), like the geodesic/circle case
            val theta = acos(cosTheta)

            // Orthonormal tangent basis at centerA: u points toward centerB, w is perpendicular to it
            val u = (b.center.toVector() - cosh(d) * cA) / sinh(d)
            val w = cA crossL u

            // Walk distance rA from centerA along the directions rotated ±θ from u
            fun pointAt(angle: Double) =
                (cosh(rA) * cA + sinh(rA) * (cos(angle) * u + sin(angle) * w)).asHyperbolic()
            listOf(pointAt(-theta), pointAt(theta))
        }

        b is Geodesic -> intersect(b, a)

        else -> error("Unsupported types")
    }
}