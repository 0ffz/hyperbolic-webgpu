package me.dvyy.hyperbolic.algebra

import androidx.collection.MutableObjectList
import me.dvyy.hyperbolic.algebra.TokenType.*
import me.dvyy.hyperbolic.model.construction.Assignment
import me.dvyy.hyperbolic.model.construction.CellResult
import me.dvyy.hyperbolic.model.construction.Cell
import me.dvyy.hyperbolic.model.construction.EvaluatedCell
import me.dvyy.hyperbolic.model.construction.MutableIssues
import me.dvyy.hyperbolic.model.geometry.LorentzMatrix
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint

/**
 * Notes:
 * - I've caught myself several times forgetting to evaluate a value, the use of Any for some functions means this isn't a type error:
 *   `isTruthy(stmt.condition)` but should be `isTruthy(evaluate(stmt.condition))`
 *   See if we can do better after the guide.
 */
class Interpreter {
    val globals = Environment()
    private var environment = globals
    fun interpretCell(cell: Cell): EvaluatedCell {
        val runtimeIssues = MutableIssues()
        val statement = cell.stmt ?: return EvaluatedCell(cell, CellResult.Unit, runtimeIssues)
        val statements = listOf(statement)
        val result = try {
            for (statement in statements.dropLast(1)) {
                execute(statement)
            }
            when (val last = statements.lastOrNull()) {
                null -> CellResult.Unit
                is Stmt.Expression -> CellResult.Value(evaluate(last.expression))
                is Stmt.Var -> {
                    execute(last)
                    val list = MutableObjectList<Assignment>().apply {
                        last.names.forEach {
                            add(Assignment(it, last.initializer, environment[it]))
                        }
                    }
                    CellResult.Assignments(list)
                }

                else -> {
                    execute(last)
                    CellResult.Unit
                }
            }
        } catch (error: RuntimeError) {
            runtimeIssues.runtimeError(error);
            CellResult.Unit
        }
        return EvaluatedCell(cell, result, runtimeIssues)
    }

    private fun execute(stmt: Stmt) {
        when (stmt) {
            is Stmt.Expression -> evaluate(stmt.expression)
            is Stmt.Print -> println(stringify(evaluate(stmt.expression)))
            is Stmt.Var -> {
                val value = stmt.initializer?.let { evaluate(it) }
                when {
                    stmt.names.size == 1 -> {
                        if (value is List<*>) throw RuntimeError(stmt.names.first(), "Got multiple values, expected multiple variables: 'a, b, c = ...'")
                        else environment.define(stmt.names.first().lexeme, value)
                    }

                    value !is List<*> -> throw RuntimeError(stmt.names.first(), "Expected list for multiple declarations")
                    stmt.names.size != value.size -> throw RuntimeError(
                        stmt.names.first(),
                        "Expected ${stmt.names.size} list values for multiple declarations, but got ${value.size}"
                    )

                    else -> stmt.names.forEachIndexed { index, token ->
                        environment.define(token.lexeme, value[index])
                    }
                }
            }

            is Stmt.Block -> executeBlock(stmt.statements, Environment(environment))
            is Stmt.If -> executeIf(stmt)
            is Stmt.While -> while (isTruthy(evaluate(stmt.condition))) {
                execute(stmt.body)
            }

            is Stmt.Function -> environment.define(stmt.name.lexeme, LoxFunction(stmt, environment))
            is Stmt.Return -> throw Return(stmt.value?.let { evaluate(it) })
        }
    }

    private fun executeIf(stmt: Stmt.If) {
        if (isTruthy(evaluate(stmt.condition))) execute(stmt.thenBranch) else if (stmt.elseBranch != null) execute(stmt.elseBranch)
    }

    fun executeBlock(statements: List<Stmt?>, environment: Environment) {
        val previous = this.environment
        try {
            this.environment = environment
            for (statement in statements) {
                execute(statement ?: continue) // TODO handle null
            }
        } finally {
            this.environment = previous
        }
    }

    fun evaluate(expr: Expr): Any? = when (expr) {
        is Expr.Literal -> expr.value
        is Expr.Grouping -> evaluate(expr.expression)
        is Expr.Unary if expr.operator.type == MINUS -> {
            checkNumberOperand(expr.operator, evaluate(expr.right))
            -(evaluate(expr.right) as Double)
        }

        is Expr.Unary if expr.operator.type == BANG -> !isTruthy(evaluate(expr.right))
        is Expr.Unary -> {}
        is Expr.Binary -> evaluateBinaryExpr(expr)
        is Expr.Variable -> environment[expr.name]
//        is Expr.Assign -> {
//            val value = evaluate(expr.value)
//            environment.define(expr.name.lexeme, value) //TODO this always sets in the current environment, never passes up
//
//            value
//        }

        is Expr.Logical -> {
            val left = evaluate(expr.left)
            when {
                expr.operator.type == OR && isTruthy(left) -> left
                expr.operator.type == AND && !isTruthy(left) -> left
                else -> evaluate(expr.right)
            }
        }

        is Expr.Call -> {
            val callee = evaluate(expr.callee)
            val arguments = expr.arguments.map { evaluate(it) }
            when (callee) {
                is LoxCallable -> {
                    if (arguments.size != callee.arity) throw RuntimeError(expr.paren, "Expected ${callee.arity} arguments but got ${arguments.size} instead.")
                    try {
                        callee.call(this, arguments)
                    } catch (e: Exception) {
                        throw RuntimeError(expr.paren, e.message ?: e.toString())
                    }
                }

                is LorentzMatrix -> {
                    if (arguments.size != 1) throw RuntimeError(expr.paren, "Matrix multiplication expects one parameter.")
                    when (val point = arguments[0]) {
                        is HyperbolicPoint -> callee * point
                        is LorentzMatrix -> callee * point
                        else -> throw RuntimeError(expr.paren, "Matrix must be multiplied by vector or other matrix")
                    }
                }

                else -> throw RuntimeError(expr.paren, "Can only call functions and classes.")
            }
        }

        is Expr.Tuple -> {
            if (expr.elements.size != 2) throw RuntimeError(expr.open, "Points can only have 2 parameters")
            val elements = expr.elements.map { evaluate(it) }
            val first = elements[0]
            val second = elements[1]
            if (first is Double && second is Double)
                HyperbolicPoint(first, second)
            else throw RuntimeError(expr.open, "Points must be a pair of two numbers.")
        }

        is Expr.Destructure -> {
            val list = evaluate(expr.callee)
//       TODO add token     if(list !is List<*>) throw RuntimeError("Right hand side of destructure must be a list")
            if (list !is List<*>) null
            else list[expr.index]
        }
    }

    private fun evaluateBinaryExpr(expr: Expr.Binary): Any? {
        val left = evaluate(expr.left)
        val right = evaluate(expr.right)

        return when (expr.operator.type) {
            GREATER -> {
                checkNumberOperands(expr.operator, left, right)
                left as Double > right as Double
            }

            GREATER_EQUAL -> {
                checkNumberOperands(expr.operator, left, right)
                left as Double >= right as Double
            }

            LESS -> {
                checkNumberOperands(expr.operator, left, right)
                (left as Double) < right as Double
            }

            LESS_EQUAL -> {
                checkNumberOperands(expr.operator, left, right)
                left as Double <= right as Double
            }

            MINUS -> {
                checkNumberOperands(expr.operator, left, right)
                left as Double - right as Double
            }

            PLUS if left is Double && right is Double -> {
                left + right
            }

            PLUS if left is String && right is String -> {
                left + right
            }

            PLUS -> throw RuntimeError(expr.operator, "Operands must be two numbers or two strings.")
            SLASH -> {
                checkNumberOperands(expr.operator, left, right)
                left as Double / right as Double
            }

            STAR -> when {
                left is Double && right is Double -> left * right
                left is LorentzMatrix && right is LorentzMatrix -> left * right
                left is LorentzMatrix && right is HyperbolicPoint -> left * right
                else -> throw RuntimeError(expr.operator, "Operands must be multipliable.")
            }

            BANG_EQUAL -> {
                !isEqual(left, right)
            }

            EQUAL_EQUAL -> {
                isEqual(left, right)
            }

            else -> {
                null
            }
        }
    }

    private fun checkNumberOperand(operator: Token, operand: Any?) {
        if (operand is Double) return
        throw RuntimeError(operator, "Operand must be a number.")
    }

    private fun checkNumberOperands(operator: Token, left: Any?, right: Any?) {
        if (left is Double && right is Double) return
        throw RuntimeError(operator, "Operands must be a numbers.")
    }

    private fun isEqual(a: Any?, b: Any?): Boolean = a == b // Kotlin should handle null case identically to Lox

    private fun isTruthy(obj: Any?): Boolean = obj != null && obj != false

    private fun stringify(obj: Any?): String = when (obj) {
        null -> "nil"
        is Double -> {
            var text = obj.toString()
            if (text.endsWith(".0")) {
                text = text.substring(0, text.length - 2)
            }
            text
        }

        else -> obj.toString()
    }

    class RuntimeError(val token: Token, override val message: String) : RuntimeException()

    internal class Return(val value: Any?) : RuntimeException(null, null)
}
