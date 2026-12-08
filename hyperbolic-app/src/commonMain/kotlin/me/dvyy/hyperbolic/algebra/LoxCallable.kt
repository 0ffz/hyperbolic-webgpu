package me.dvyy.hyperbolic.algebra

import me.dvyy.hyperbolic.model.primitive.LorentzMatrix

interface LoxCallable {
    val arity: Int
    fun call(interpreter: Interpreter, arguments: List<Any?>): Any?
}

/**
 * A built-in construction. Constructions are assumed to commute with isometries, `f(G x) = G f(x)`, so moving every
 * argument by `G` moves the result by `G`. Those that don't say how an argument has to move via [argumentTransform].
 */
interface ConstructionCallable : LoxCallable {
    /**
     * How the shape passed as argument [index] has to move for the result to move by [target], given the call's
     * evaluated [arguments].
     */
    fun argumentTransform(target: LorentzMatrix, index: Int, arguments: List<Any?>): LorentzMatrix? = target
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

fun interface ArgumentTransform {
    /**
     * Given a [target] transform and arguments for this function, choose a matrix to pass to the argument at [index].
     * If null, the argument is invariant and not considered a dependent shape.
     */
    fun transform(target: LorentzMatrix, index: Int, arguments: List<Any?>): LorentzMatrix?
}

inline fun constructionFunction(
    arity: Int,
    argumentTransform: ArgumentTransform = ArgumentTransform { target, _, _ -> target },
    crossinline call: Interpreter.(arguments: List<Any?>) -> Any?,
) = object : ConstructionCallable {
    override val arity: Int = arity
    override fun call(interpreter: Interpreter, arguments: List<Any?>): Any? {
        return call(interpreter, arguments)
    }

    override fun argumentTransform(target: LorentzMatrix, index: Int, arguments: List<Any?>): LorentzMatrix? =
        argumentTransform.transform(target, index, arguments)

    override fun toString(): String = "<native fn>"
}
