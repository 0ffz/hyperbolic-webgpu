import Cube.cubePositionOffset
import Cube.cubeUVOffset
import Cube.cubeVertexCount
import io.ygdrasil.webgpu.*
import korlibs.math.geom.Angle
import korlibs.math.geom.Matrix4
import me.dvyy.memorysegment.byteSize
import me.dvyy.memorysegment.copyTo
import kotlin.math.PI

class RotatingCubeScene(val context: WGPUContext) : AutoCloseable {

    var frame = 0
    protected val autoClosableContext = AutoClosableContext()
    private val swapchainContext = AutoClosableContext()

    internal val device: GPUDevice
        get() = context.device

    internal val renderingContext: RenderingContext
        get() = context.renderingContext

    lateinit var renderPipeline: GPURenderPipeline
    lateinit var projectionMatrix: Matrix4
    lateinit var renderPassDescriptor: RenderPassDescriptor
    lateinit var uniformBuffer: GPUBuffer
    lateinit var trianglePlanesBuffer: GPUBuffer
    lateinit var uniformBindGroup: GPUBindGroup
    lateinit var verticesBuffer: GPUBuffer

    // Create dummy texture, as we manipulate immutable data and we need to assign a texture early
    val dummyTexture by lazy {
        device.createTexture(
            TextureDescriptor(
                size = Extent3D(1u, 1u),
                format = GPUTextureFormat.Depth24Plus,
                usage = setOf(GPUTextureUsage.RenderAttachment),
            )
        ).also { with(autoClosableContext) { it.bind() } }
    }

    fun resize(width: UInt, height: UInt) = with(swapchainContext) {
        swapchainContext.close()
        println("New size is $width by $height")
        val aspect = width.toDouble() / height.toDouble()
        val fox = Angle.fromRadians((2 * PI) / 5)
        projectionMatrix = Matrix4.perspective(fox, aspect, 1.0, 100.0)


        val depthTexture = device.createTexture(
            TextureDescriptor(
                size = Extent3D(renderingContext.width, renderingContext.height),
                format = GPUTextureFormat.Depth24Plus,
                usage = setOf(GPUTextureUsage.RenderAttachment),
            )
        ).bind()
        renderPassDescriptor = RenderPassDescriptor(
            colorAttachments = listOf(
                RenderPassColorAttachment(
                    view = dummyTexture.createView().bind(), // Assigned later
                    loadOp = GPULoadOp.Clear,
                    clearValue = Color(0.35, 0.35, 0.35, 1.0),
                    storeOp = GPUStoreOp.Store,
                )
            ),
            depthStencilAttachment = RenderPassDepthStencilAttachment(
                view = depthTexture.createView().bind(),
                depthClearValue = 1.0f,
                depthLoadOp = GPULoadOp.Clear,
                depthStoreOp = GPUStoreOp.Store
            )
        )
    }

    fun initialize() = with(autoClosableContext) {

        // Create a vertex buffer from the cube data.
        verticesBuffer = device.createBuffer(
            BufferDescriptor(
                size = Cube.vertices.segment.byteSize,
                usage = setOf(GPUBufferUsage.Vertex),
                mappedAtCreation = true
            )
        ).bind()
        Cube.vertices.segment.copyTo(verticesBuffer.getMappedRange().asMemorySegment())
        verticesBuffer.unmap()

        val vertModule = device.createShaderModule(
            ShaderModuleDescriptor(
                code = Shader.vertexCode
            )
        ).bind()
        val fragModule = device.createShaderModule(
            ShaderModuleDescriptor(
                code = Shader.fragmentCode
            )
        ).bind()

        renderPipeline = device.createRenderPipeline(
            RenderPipelineDescriptor(
                vertex = VertexState(
                    entryPoint = Shader.vertexEntryPoint,
                    module = vertModule,
                    buffers = listOf(
                        VertexBufferLayout(
                            arrayStride = TriangleVertex.byteSize,
                            attributes = listOf(
                                //TODO convert struct layout automatically
                                VertexAttribute(
                                    shaderLocation = 0u,
                                    offset = cubePositionOffset,
                                    format = GPUVertexFormat.Float32x3
                                ),
                                VertexAttribute(
                                    shaderLocation = 1u,
                                    offset = cubeUVOffset,
                                    format = GPUVertexFormat.Float32x2
                                ),
                                VertexAttribute(
                                    shaderLocation = 2u,
                                    offset = cubeUVOffset + 8uL,
                                    format = GPUVertexFormat.Sint32
                                )
                            )
                        )
                    )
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
                    cullMode = GPUCullMode.Back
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
        ).bind()

        val uniformBufferSize = 4uL * 16uL; // 4x4 matrix
        uniformBuffer = device.createBuffer(
            BufferDescriptor(
                size = uniformBufferSize,
                usage = setOf(GPUBufferUsage.Uniform, GPUBufferUsage.CopyDst)
            )
        ).bind()

        trianglePlanesBuffer = device.createBuffer(
            BufferDescriptor(
                size = Cube.planes.segment.byteSize,
                usage = setOf(GPUBufferUsage.Storage, GPUBufferUsage.CopyDst)
            )
        ).bind()
        device.queue.writeBuffer(trianglePlanesBuffer, 0uL, Cube.planes.segment.asArrayBuffer())


        uniformBindGroup = device.createBindGroup(
            BindGroupDescriptor(
                layout = renderPipeline.getBindGroupLayout(0u),
                entries = listOf(
                    BindGroupEntry(
                        binding = 0u,
                        resource = BufferBinding(buffer = uniformBuffer)
                    ),
                    BindGroupEntry(
                        binding = 1u,
                        resource = BufferBinding(buffer = trianglePlanesBuffer)
                    )
                )
            )
        ).bind()

        resize(renderingContext.width, renderingContext.height)
    }


    fun AutoClosableContext.render() {
        val transformationMatrix = getTransformationMatrix(
            frame / 100.0,
            projectionMatrix
        )

        transformationMatrix.asArraybuffer {
            device.queue.writeBuffer(
                uniformBuffer,
                0u,
                it
            )
        }

        renderPassDescriptor = renderPassDescriptor.copy(
            colorAttachments = listOf(
                (renderPassDescriptor.colorAttachments[0] as RenderPassColorAttachment).copy(
                    view = renderingContext.getCurrentTexture()
                        .createView()
                        .bind()
                )
            )
        )

        val encoder = device.createCommandEncoder()
            .bind()

        encoder.beginRenderPass(renderPassDescriptor) {
            setPipeline(renderPipeline)
            setBindGroup(0u, uniformBindGroup)
            setVertexBuffer(0u, verticesBuffer)
            draw(cubeVertexCount)
            end()
        }

        val commandBuffer = encoder.finish()
            .bind()

        device.queue.submit(listOf(commandBuffer))

    }

    private fun getTransformationMatrix(angle: Double, projectionMatrix: Matrix4): FloatArray {
        var viewMatrix = Matrix4.IDENTITY
        viewMatrix = viewMatrix.translated(0, 0, -5)

        viewMatrix = viewMatrix.rotated(
            Angle.fromRadians(Angle.fromRadians(angle).sine),
            Angle.fromRadians(Angle.fromRadians(angle).cosine),
            Angle.fromRadians(0)
        )

        return (projectionMatrix * viewMatrix).copyToColumns()
    }

    override fun close() {
        swapchainContext.close()
        autoClosableContext.close()
    }
}

