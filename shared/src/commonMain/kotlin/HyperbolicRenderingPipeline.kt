import TriangleVertex.Companion.byteSize
import TriangleVertex.Companion.cubePositionOffset
import TriangleVertex.Companion.cubeUVOffset
import io.ygdrasil.webgpu.*
import me.dvyy.engine.core.resources.GPUResourceManager
import me.dvyy.engine.core.resources.ResourceScope
import me.dvyy.engine.core.resources.unaryPlus

//data class HyperbolicRenderingPipeline(val renderPipeline: GPURenderPipeline, val bindGroup: GPUBindGroup) {
//    companion object {
//        context(resources: ResourceScope, gpuResources: GPUResourceManager)
//        operator fun invoke(
//            uniformBuffer: GPUBuffer,
//            trianglePlanesBuffer: GPUBuffer,
//        ): HyperbolicRenderingPipeline {
//                RenderPipelineDescriptor(
//                    vertex = VertexState(
//                        entryPoint = Shader.vertexEntryPoint,
//                        module = vertModule,
//                        buffers = listOf(VertexBufferLayout(
//                            arrayStride = byteSize,
//                            attributes = listOf(
//                                //TODO convert struct layout automatically
//                                VertexAttribute(
//                                    shaderLocation = 0u,
//                                    offset = cubePositionOffset,
//                                    format = GPUVertexFormat.Float32x3
//                                ),
//                                VertexAttribute(
//                                    shaderLocation = 1u,
//                                    offset = cubeUVOffset,
//                                    format = GPUVertexFormat.Float32x2
//                                ),
//                                VertexAttribute(
//                                    shaderLocation = 2u,
//                                    offset = cubeUVOffset + 8uL,
//                                    format = GPUVertexFormat.Sint32
//                                )
//                            )
//                        ))
//                    ),
//                    fragment = FragmentState(
//                        entryPoint = Shader.fragmentEntryPoint,
//                        module = fragModule,
//                        targets = listOf(
//                            ColorTargetState(
//                                format = engine.textureFormat,
//                                blend = BlendState(
//                                    color = BlendComponent(
//                                        GPUBlendOperation.Add,
//                                        GPUBlendFactor.SrcAlpha,
//                                        GPUBlendFactor.OneMinusSrcAlpha
//                                    ),
//                                    alpha = BlendComponent(
//                                        GPUBlendOperation.Add,
//                                        GPUBlendFactor.One,
//                                        GPUBlendFactor.OneMinusSrcAlpha
//                                    ),
//                                ),
//                            )
//                        )
//                    ),
//                    primitive = PrimitiveState(
//                        topology = GPUPrimitiveTopology.TriangleStrip,
//                        cullMode = GPUCullMode.None
//                    ),
//                    depthStencil = DepthStencilState(
//                        depthWriteEnabled = true,
//                        depthCompare = GPUCompareFunction.Less,
//                        format = GPUTextureFormat.Depth24Plus
//                    ),
//                    multisample = MultisampleState(
//                        count = 1u,
//                        mask = 0xFFFFFFFu
//                    )
//                )
//            val uniformBindGroup = +engine.device.createBindGroup(
//                BindGroupDescriptor(
//                    layout = renderPipeline.getBindGroupLayout(0u),
//                    entries = binds(uniformBuffer, trianglePlanesBuffer)
//                )
//            )
//
//            return HyperbolicRenderingPipeline(renderPipeline, uniformBindGroup)
//        }
//    }
//}