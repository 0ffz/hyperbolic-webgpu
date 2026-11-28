package me.dvyy.hyperbolic.model.construction

import io.ygdrasil.webgpu.Color
import me.dvyy.engine.ui.theme.Colors

data class DisplayOptions(
    val color: Color,
    val borderWidth: Float = 2f,
) {
    val isVisible get() = color != Colors.transparent
}