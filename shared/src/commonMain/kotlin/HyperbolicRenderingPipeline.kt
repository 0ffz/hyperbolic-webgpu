import io.ygdrasil.webgpu.BindGroupDescriptor
import io.ygdrasil.webgpu.BlendComponent
import io.ygdrasil.webgpu.BlendState
import io.ygdrasil.webgpu.ColorTargetState
import io.ygdrasil.webgpu.DepthStencilState
import io.ygdrasil.webgpu.FragmentState
import io.ygdrasil.webgpu.GPUBindGroup
import io.ygdrasil.webgpu.GPUBlendFactor
import io.ygdrasil.webgpu.GPUBlendOperation
import io.ygdrasil.webgpu.GPUBuffer
import io.ygdrasil.webgpu.GPUCompareFunction
import io.ygdrasil.webgpu.GPUCullMode
import io.ygdrasil.webgpu.GPUPrimitiveTopology
import io.ygdrasil.webgpu.GPURenderPipeline
import io.ygdrasil.webgpu.GPUTextureFormat
import io.ygdrasil.webgpu.MultisampleState
import io.ygdrasil.webgpu.PrimitiveState
import io.ygdrasil.webgpu.RenderPipelineDescriptor
import io.ygdrasil.webgpu.RenderingContext
import io.ygdrasil.webgpu.ShaderModuleDescriptor
import io.ygdrasil.webgpu.VertexState
import me.dvyy.engine.core.resources.UsesResources
import me.dvyy.engine.core.resources.unaryPlus

data class HyperbolicRenderingPipeline(val renderPipeline: GPURenderPipeline, val bindGroup: GPUBindGroup) {
    companion object {
        context(resources: UsesResources, engine: Engine, renderingContext: RenderingContext)
        operator fun invoke(
            uniformBuffer: GPUBuffer,
            trianglePlanesBuffer: GPUBuffer,
        ): HyperbolicRenderingPipeline {
            val vertModule = +engine.device.createShaderModule(ShaderModuleDescriptor(code = Shader.vertexCode))
            val fragModule = +engine.device.createShaderModule(ShaderModuleDescriptor(code = Shader.fragmentCode))
            val renderPipeline = +engine.device.createRenderPipeline(
                RenderPipelineDescriptor(
                    vertex = VertexState(
                        entryPoint = Shader.vertexEntryPoint,
                        module = vertModule,
                        buffers = listOf(TriangleVertex.vertexBufferLayout)
                    ),
                    fragment = FragmentState(
                        entryPoint = Shader.fragmentEntryPoint,
                        module = fragModule,
                        targets = listOf(
                            ColorTargetState(
                                format = renderingContext.textureFormat,
                                blend = BlendState(
                                    color = BlendComponent(
                                        GPUBlendOperation.Add,
                                        GPUBlendFactor.SrcAlpha,
                                        GPUBlendFactor.OneMinusSrcAlpha
                                    ),
                                    alpha = BlendComponent(
                                        GPUBlendOperation.Add,
                                        GPUBlendFactor.One,
                                        GPUBlendFactor.OneMinusSrcAlpha
                                    ),
                                ),
                            )
                        )
                    ),
                    primitive = PrimitiveState(
                        topology = GPUPrimitiveTopology.TriangleStrip,
                        cullMode = GPUCullMode.None
                    ),
                    depthStencil = DepthStencilState(
                        depthWriteEnabled = true,
                        depthCompare = GPUCompareFunction.Less,
                        format = GPUTextureFormat.Depth24Plus
                    ),
                    multisample = MultisampleState(
                        count = 1u,
                        mask = 0xFFFFFFFu
                    )
                )
            )
            val uniformBindGroup = +engine.device.createBindGroup(
                BindGroupDescriptor(
                    layout = renderPipeline.getBindGroupLayout(0u),
                    entries = binds(uniformBuffer, trianglePlanesBuffer)
                )
            )

            return HyperbolicRenderingPipeline(renderPipeline, uniformBindGroup)
        }
    }
}