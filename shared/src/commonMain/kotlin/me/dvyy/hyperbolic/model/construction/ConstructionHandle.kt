package me.dvyy.hyperbolic.model.construction

import kotlin.jvm.JvmInline

/** Stable id of a shape in a [Construction]. Ids are never reused, so handles stay valid across undo. */
@JvmInline
value class ConstructionHandle<T>(val id: Int) : HandleOrInline<T>

@JvmInline
value class Inline<T>(val value: T): HandleOrInline<T>

sealed interface HandleOrInline<T>