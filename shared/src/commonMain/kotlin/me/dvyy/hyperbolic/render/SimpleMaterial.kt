package me.dvyy.hyperbolic.render

import SimpleShader
import io.ygdrasil.webgpu.GPUCullMode
import io.ygdrasil.webgpu.GPUPrimitiveTopology
import io.ygdrasil.webgpu.PrimitiveState
import me.dvyy.engine.core.MaterialDefinition
import me.dvyy.engine.core.resources.ShaderDefinition

/** Simple material that just renders a triangle without binding anything */
object SimpleMaterial : MaterialDefinition(
    vertexShader = ShaderDefinition(SimpleShader.vertexCode, SimpleShader.vertexEntryPoint),
    fragmentShader = ShaderDefinition(SimpleShader.fragmentCode, SimpleShader.fragmentEntryPoint),
    primitive = PrimitiveState(
        topology = GPUPrimitiveTopology.TriangleList,
        cullMode = GPUCullMode.None
    )
)