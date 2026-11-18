package me.dvyy.hyperbolic.model.construction

import kotlinx.collections.immutable.PersistentList

data class Expression<P : Expressions.Parameters, R>(
    val type: Operation<P, R>,
    val data: PersistentList<Atom<*>>,
) {
    val uses by lazy { data.filterIsInstance<Var<*>>() }

    context(construction: Construction)
    fun evaluate(): R {
        return type.evaluate(construction, data)
    }
}

data class Argument<T>(
    val parameter: Parameter<T>,
    val atom: Atom<T>,
    val update: (new: Atom<T>) -> Unit,
)

//context(construction: Construction)
//inline fun <reified T> Argument<*>.ifKind(block: (Argument<T>) -> Unit) {
//    if (construction[atom] is T) block(this as Argument<T>)
//}
