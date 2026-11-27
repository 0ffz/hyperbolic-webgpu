package me.dvyy.hyperbolic.model.construction

import io.ygdrasil.webgpu.Color

data class RenderOptions(
    val color: Color,
    val borderWidth: Float = 2f,
)