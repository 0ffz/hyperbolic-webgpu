package me.dvyy.hyperbolic.model.construction

import me.dvyy.hyperbolic.model.primitive.Primitive

data class DisplayedPrimitive<T : Primitive>(val name: String, val primitive: T, val displayOptions: DisplayOptions) {
    override fun toString(): String = name
}