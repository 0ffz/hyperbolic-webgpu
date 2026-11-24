package me.dvyy.hyperbolic.model.construction

import me.dvyy.hyperbolic.algebra.Expr
import me.dvyy.hyperbolic.algebra.Interpreter
import me.dvyy.hyperbolic.algebra.Stmt
import me.dvyy.hyperbolic.algebra.Token

class Resolver(val interpreter: Interpreter) {
    val assignments = mutableMapOf<String, CodeCell>()
//    val freePoints  = mutableMapOf<String, FreePoint>()

    fun cellFor(name: Token): CodeCell? {
        return assignments[name.lexeme]
    }

    fun freePoints(cell: CodeCell): Set<Pair<CodeCell, Expr.Tuple>> {
        val stmt = cell.stmt as? Stmt.Var ?: return setOf()
        return freePoints(cell, stmt.initializer ?: return setOf())
    }

    private fun freePoints(
        cell: CodeCell,
        expr: Expr,
    ): Set<Pair<CodeCell, Expr.Tuple>> {
        return when (expr) {
            // Base case: a free point is a tuple of two numbers
            is Expr.Tuple if expr.elements.size == 2 && isNumber(expr.elements[0]) && isNumber(expr.elements[1]) -> {
                setOf(cell to expr)
            }

            is Expr.Unary -> freePoints(cell, expr.right)

            is Expr.Call -> {
                buildSet { expr.arguments.forEach { addAll(freePoints(cell, it)) } }
            }

            is Expr.Variable -> {
                val cell = cellFor(expr.name) ?: return setOf()
                freePoints(cell)
            }

            else -> setOf()
        }
    }

    fun isNumber(expr: Expr): Boolean = (expr is Expr.Literal && expr.value is Double) || (expr is Expr.Unary && isNumber(expr.right))

    fun resolve(cell: CodeCell) {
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