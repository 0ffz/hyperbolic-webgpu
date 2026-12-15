package me.dvyy.engine.ui.render

import UiShader
import io.ygdrasil.webgpu.GPUCompareFunction
import io.ygdrasil.webgpu.GPUCullMode
import io.ygdrasil.webgpu.GPUPrimitiveTopology
import io.ygdrasil.webgpu.PrimitiveState
import me.dvyy.engine.core.MaterialDefinition
import me.dvyy.engine.core.resources.ShaderDefinition
import me.dvyy.engine.ui.shaders.UiQuad
import me.dvyy.engine.ui.shaders.UiUniforms

object UiMaterial : MaterialDefinition(
    vertexShader = ShaderDefinition(UiShader.vertexCode, UiShader.vertexEntryPoint),
    fragmentShader = ShaderDefinition(UiShader.fragmentCode, UiShader.fragmentEntryPoint),
    depthWrite = false,
    depthCompare = GPUCompareFunction.Always,
    primitive = PrimitiveState(
        topology = GPUPrimitiveTopology.TriangleList,
        cullMode = GPUCullMode.None
    )
) {
    val uniforms = uniform(0, 0, UiUniforms)
    val quads = storage(0, 1, UiQuad)
    val texture = texture(1, 1)
    val sampler = sampler(2, 1)
}
