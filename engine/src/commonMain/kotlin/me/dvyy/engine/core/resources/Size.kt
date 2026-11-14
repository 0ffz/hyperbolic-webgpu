package me.dvyy.engine.core.resources

sealed interface Size {
    data class Relative(val widthPercent: Float = 1f, val heightPercent: Float = 1f) : Size
    data class Fixed(val width: Int, val height: Int) : Size
}