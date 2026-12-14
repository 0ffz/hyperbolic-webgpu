package me.dvyy.engine.core.resources

import io.ygdrasil.webgpu.GPUShaderModule

data class ShaderDefinition(
    val code: String,
    val entry: String,
)

data class Shader(
    val module: GPUShaderModule,
    val entry: String,
)