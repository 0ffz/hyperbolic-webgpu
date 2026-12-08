package me.dvyy.hyperbolic.model.construction

import me.dvyy.hyperbolic.algebra.*
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.LorentzMatrix
import kotlin.math.abs
import kotlin.math.max

class Resolver(val interpreter: Interpreter) {
    val assignments = mutableMapOf<String, Cell>()
//    val freePoints  = mutableMapOf<String, FreePoint>()

    fun cellFor(name: Token): Cell? {
        return assignments[name.lexeme]
    }

    /** A free point is identified by the tuple literal that defines it and the cell containing that literal. */
    data class FreePointKey(val cell: Cell, val tuple: Expr.Tuple)


    fun freePoints(target: LorentzMatrix, cell: Cell): Map<FreePointKey, HyperbolicPoint>? {
        val points = mutableSetOf<FreePointKey>()
        val required = mutableListOf<LorentzMatrix>()
        FreePointWalk(points, required).collect(target, cell)
        val shared = required.firstOrNull() ?: target
        if (required.any { !it.approxEquals(shared) }) return null
        return points.associateWith { shared * (interpreter.evaluate(it.tuple) as? HyperbolicPoint ?: return null) }
    }

    private inner class FreePointWalk(
        val points: MutableSet<FreePointKey>,
        val required: MutableList<LorentzMatrix>,
    ) {
        fun collect(
            target: LorentzMatrix,
            cell: Cell,
            expr: Expr,
        ) {
            when (expr) {
                // Base case: a free point is a tuple of two numbers
                is Expr.Tuple if expr.elements.size == 2 && isNumber(expr.elements[0]) && isNumber(expr.elements[1]) -> {
                    points += FreePointKey(cell, expr)
                    if (target != null) required += target
                }

                is Expr.Unary -> collect(target, cell, expr.right)

                is Expr.Call -> {
                    val function = interpreter.evaluate(expr.callee) as? ConstructionCallable ?: return
                    val arguments = expr.arguments.map { interpreter.evaluate(it) }
                    expr.arguments.forEachIndexed { index, argument ->
                        // Only shapes move with the result, other values (numbers, matrices) are left unchanged by isometries
                        val argumentTarget = //if (target != null && arguments[index] is HyperbolicShape)
                            function.argumentTransform(target, index, arguments)
                        //else null
                        if (argumentTarget == null) return@forEachIndexed
                        collect(argumentTarget, cell, argument)
                    }
                }

                is Expr.Variable -> collect(target, cellFor(expr.name) ?: return)

                else -> {}
            }
        }

        fun collect(
            target: LorentzMatrix,
            cell: Cell,
        ) {
            val stmt = cell.stmt as? Stmt.Var ?: return
            collect(target, cell, stmt.initializer ?: return)
        }

    }

    fun isNumber(expr: Expr): Boolean = (expr is Expr.Literal && expr.value is Double) || (expr is Expr.Unary && isNumber(expr.right))

    fun resolve(cell: Cell) {
        when (val stmt = cell.stmt) {
            is Stmt.Var -> {
                stmt.names.forEach {
                    assignments[it.lexeme] = cell
                }

//                val expr = stmt.initializer
//                if(expr is Expr.Tuple && expr.elements.size == 2 && isNumber(expr.elements[0]) && isNumber(expr.elements[1])) {
//                    val x = (expr.elements[0] as Expr.Literal).value as Double
//                    val y = (expr.elements[1] as Expr.Literal).value as Double
//                    freePoints[stmt.name.lexeme] = FreePoint(cell, stmt, HyperbolicPoint(x,y))
//                }
            }

            else -> {}
        }
    }
}

/** Max difference between matrix entries, relative to their size, for two paths to count as the same move. */
private const val AGREEMENT_EPSILON = 1e-9

private fun LorentzMatrix.approxEquals(other: LorentzMatrix): Boolean {
    var maxDiff = 0.0
    var maxEntry = 1.0
    for (row in 0..2) for (col in 0..2) {
        maxDiff = max(maxDiff, abs(matrix[row, col] - other.matrix[row, col]))
        maxEntry = max(maxEntry, abs(matrix[row, col]))
    }
    return maxDiff <= AGREEMENT_EPSILON * maxEntry
}
