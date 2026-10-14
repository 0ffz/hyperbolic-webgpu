package me.dvyy.hyperbolic.model.construction

import kotlin.jvm.JvmInline

/** Stable id of a shape in a [Construction]. Ids are never reused, so handles stay valid across undo. */
@JvmInline
value class PrimitiveHandle<T>(val id: Int)