package me.dvyy.hyperbolic.model.construction

import me.dvyy.hyperbolic.algebra.Interpreter
import me.dvyy.hyperbolic.algebra.Token
import me.dvyy.hyperbolic.algebra.TokenType

abstract class Issues {
    abstract val errors: List<MutableIssues.CodeError>
    abstract val runtimeErrors: List<MutableIssues.CodeError>

    val hasIssues get() = errors.isNotEmpty() || runtimeErrors.isNotEmpty()

    inline fun forEachError(block: (MutableIssues.CodeError) -> Unit) {
        errors.forEach { block(it) }
        runtimeErrors.forEach { block(it) }
    }

}

class MutableIssues : Issues() {
    data class CodeError(val token: Token, val message: String)

    override val errors = mutableListOf<CodeError>()
    override val runtimeErrors = mutableListOf<CodeError>()


    fun runtimeError(error: Interpreter.RuntimeError) {
        //TODO print as error
//        println("${error.message}\n[line ${error.token.line}]")
        runtimeErrors += CodeError(error.token, error.message)
    }

    fun error(line: Int, message: String?) {
        //TODO
//        parseError += CodeError(token, message)
    }

    fun error(token: Token, message: String?) {
        val message = if (token.type == TokenType.EOF) {
            "At end: $message"
        } else {
            "At '${token.lexeme}': $message"
        }
        errors += CodeError(token, message)
    }
}