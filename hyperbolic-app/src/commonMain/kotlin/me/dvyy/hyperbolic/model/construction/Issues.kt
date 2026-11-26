package me.dvyy.hyperbolic.model.construction

import androidx.collection.ObjectList
import androidx.collection.mutableObjectListOf
import me.dvyy.hyperbolic.algebra.Interpreter
import me.dvyy.hyperbolic.algebra.Token
import me.dvyy.hyperbolic.algebra.TokenType

abstract class Issues {
    abstract val errors: ObjectList<MutableIssues.CodeError>
    //TODO warnings and suggestions

    val hasIssues get() = errors.isNotEmpty()
}

class MutableIssues : Issues() {
    data class CodeError(val token: Token, val message: String)

    override val errors = mutableObjectListOf<CodeError>()


    fun runtimeError(error: Interpreter.RuntimeError) {
        errors += CodeError(error.token, error.message)
    }

    fun error(line: Int, message: String?) {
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