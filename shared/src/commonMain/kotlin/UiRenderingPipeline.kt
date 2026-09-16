import io.ygdrasil.webgpu.*
import me.dvyy.engine.core.resources.UsesResources
import me.dvyy.engine.core.resources.unaryPlus
import me.dvyy.engine.core.text.MSDFAtlas
import me.dvyy.memorysegment.MemorySegment
import me.dvyy.memorysegment.asMemorySegment

data class UiRenderingPipeline(val renderPipeline: GPURenderPipeline, val bindGroup: GPUBindGroup) {
    companion object {
        @OptIn(ExperimentalUnsignedTypes::class)
        context(resources: UsesResources, engine: Engine, renderingContext: RenderingContext)
        operator fun invoke(
            msdfAtlas: MSDFAtlas,
            fontTexture: MemorySegment,
            uniforms: GPUBuffer,
            rectBuffer: GPUBuffer,
        ): UiRenderingPipeline {
            val vertModule = +engine.device.createShaderModule(ShaderModuleDescriptor(code = UiShader.vertexCode))
            val fragModule = +engine.device.createShaderModule(ShaderModuleDescriptor(code = UiShader.fragmentCode))
            val renderPipeline = +engine.device.createRenderPipeline(
                RenderPipelineDescriptor(
                    vertex = VertexState(
                        entryPoint = UiShader.vertexEntryPoint,
                        module = vertModule,
                    ),
                    fragment = FragmentState(
                        entryPoint = UiShader.fragmentEntryPoint,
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
                        topology = GPUPrimitiveTopology.TriangleList,
                        cullMode = GPUCullMode.None
                    ),
                    depthStencil = DepthStencilState(
                        depthWriteEnabled = false,
                        depthCompare = GPUCompareFunction.Always,
                        format = GPUTextureFormat.Depth24Plus
                    ),
                    multisample = MultisampleState(
                        count = 1u,
                        mask = 0xFFFFFFFu
                    )
                )
            )
            val width = msdfAtlas.atlas.width.toUInt()
            val height = msdfAtlas.atlas.height.toUInt()
            val texture = +engine.device.createTexture(TextureDescriptor(size = Extent3D(width, height), format = GPUTextureFormat.RGBA8Unorm, usage = setOf(GPUTextureUsage.TextureBinding, GPUTextureUsage.CopyDst)))

            engine.device.queue.writeTexture(
                TexelCopyTextureInfo(texture),
                fontTexture.asArrayBuffer(),
                TexelCopyBufferLayout(bytesPerRow = width * 4u, rowsPerImage = height),
                Extent3D(width, height)
            )
            val view = texture.createView(
                TextureViewDescriptor(
                    dimension = GPUTextureViewDimension.TwoD,
                )
            )
            val sampler = +engine.device.createSampler(SamplerDescriptor(magFilter = GPUFilterMode.Linear))
            val uniformBindGroup = +engine.device.createBindGroup(
                BindGroupDescriptor(
                    layout = renderPipeline.getBindGroupLayout(0u),
                    entries = listOf(
                        BindGroupEntry(0u, BufferBinding(uniforms)),
                        BindGroupEntry(1u, BufferBinding(rectBuffer)),
                        BindGroupEntry(2u, view),
                        BindGroupEntry(3u, sampler),
                    )
                )
            )

            return UiRenderingPipeline(renderPipeline, uniformBindGroup)
        }
    }

}