package me.dvyy.hyperbolic.algebra

interface LoxCallable {
    val arity: Int
    fun call(interpreter: Interpreter, arguments: List<Any?>): Any?
}

data class LoxFunction(
    val declaration: Stmt.Function,
    val closure: Environment,
) : LoxCallable {
    override val arity: Int = declaration.params.size

    override fun call(interpreter: Interpreter, arguments: List<Any?>): Any? {
        val environment = Environment(closure)
        for ((i, declaration) in declaration.params.withIndex()) {
            environment.define(declaration.lexeme, arguments[i])
        }
        try {
            interpreter.executeBlock(declaration.body, environment)
        } catch (returnValue: Interpreter.Return) {
            return returnValue.value
        }
        return null
    }

    override fun toString(): String = "<fn ${declaration.name.lexeme}>"
}

inline fun nativeLoxCallable(
    arity: Int,
    crossinline call: Interpreter.(arguments: List<Any?>) -> Any?,
) = object : LoxCallable {
    override val arity: Int = arity
    override fun call(interpreter: Interpreter, arguments: List<Any?>): Any? {
        return call(interpreter, arguments)
    }

    override fun toString(): String = "<native fn>"
}
