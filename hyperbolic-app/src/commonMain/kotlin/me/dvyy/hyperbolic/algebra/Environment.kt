package me.dvyy.hyperbolic.algebra

class Environment(
    val enclosing: Environment? = null,
) {
    private val values = mutableMapOf<String, Any?>()
    fun getAll() = values.toMap()
    operator fun get(name: Token): Any? = when {
        name.lexeme in values -> values[name.lexeme]
        enclosing != null -> enclosing[name]
        else -> throw Interpreter.RuntimeError(name, "Undefined variable '${name.lexeme}'.")
    }

    fun define(name: String, value: Any?) {
        values[name] = value
    }

    fun assign(name: Token, value: Any?) {
        when {
            name.lexeme in values -> values[name.lexeme] = value
            enclosing != null -> enclosing.assign(name, value)
            else -> throw Interpreter.RuntimeError(name, "Undefined variable '${name.lexeme}'.")
        }
    }
}