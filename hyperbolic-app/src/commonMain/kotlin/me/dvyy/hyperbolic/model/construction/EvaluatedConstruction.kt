package me.dvyy.hyperbolic.model.construction

import me.dvyy.hyperbolic.algebra.Interpreter
import me.dvyy.hyperbolic.algebra.Parser
import me.dvyy.hyperbolic.algebra.nativeLoxCallable
import me.dvyy.hyperbolic.model.geometry.LorentzMatrix
import me.dvyy.hyperbolic.model.geometry.asHyperbolic
import me.dvyy.hyperbolic.model.geometry.dotL
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.Primitive
import kotlin.math.sqrt

data class EvaluatedConstruction(
    val state: ConstructionState,
) {
    val interpreter = Interpreter().apply {
        globals.apply {
            define("pt", nativeLoxCallable(2) {
                HyperbolicPoint(it[0] as Double, it[1] as Double).also { println("Point $it") }
            })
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
        }
    }
    val resolver = Resolver(interpreter).apply {
        state.cells.forEach { resolve(it) }
    }
    val results: List<Pair<CodeCell, CellResult>> = state.cells.map {
        val parser = Parser(it.tokens)
        it to try {
            val parsed = parser.parse().filterNotNull()
            interpreter.interpretCell(parsed)
        } catch (e: Exception) {
            println(e.message)
            CellResult.Unit
        }
    }
}