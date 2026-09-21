package me.dvyy.hyperbolic

import io.ygdrasil.webgpu.GPUCullMode
import io.ygdrasil.webgpu.GPUPrimitiveTopology
import io.ygdrasil.webgpu.PrimitiveState
import me.dvyy.engine.core.MaterialDefinition
import me.dvyy.engine.core.resources.ShaderDefinition

object HyperbolicMaterial : MaterialDefinition(
    vertexShader = ShaderDefinition(Shader.vertexCode, Shader.vertexEntryPoint),
    fragmentShader = ShaderDefinition(Shader.fragmentCode, Shader.fragmentEntryPoint),
    primitive = PrimitiveState(
        topology = GPUPrimitiveTopology.TriangleStrip,
        cullMode = GPUCullMode.None
    )
) {
    val camera = uniform(0, 0, CameraUniforms)
    val vertices = storage(0, 1, TriangleVertex.Companion)
    val planes = storage(1, 1, TrianglePlanes)
}