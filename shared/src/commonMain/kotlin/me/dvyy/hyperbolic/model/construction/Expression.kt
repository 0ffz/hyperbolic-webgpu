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
    val kind: Kind<T>,
    val parameter: Parameter<T>,
    val atom: Atom<T>,
    val update: (new: Atom<T>) -> Unit,
)

inline fun <T> Argument<*>.ifKind(kind: Kind<T>, block: (Argument<T>) -> Unit) {
    if (this.kind == kind) block(this as Argument<T>)
}
