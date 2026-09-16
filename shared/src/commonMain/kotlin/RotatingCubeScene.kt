import io.ygdrasil.webgpu.*
import korlibs.image.format.ImageFormat
import korlibs.image.format.PNG
import korlibs.io.async.runBlockingNoJs
import korlibs.math.geom.Angle
import korlibs.math.geom.Matrix4
import korlibs.math.geom.Vector2F
import kotlinx.serialization.json.Json
import me.dvyy.engine.core.resources.ResourceHolder
import me.dvyy.engine.core.resources.unaryPlus
import me.dvyy.engine.core.text.MSDFAtlas
import me.dvyy.memorysegment.asMemorySegment
import me.dvyy.shared.generated.resources.Res
import kotlin.math.PI

data class Engine(val device: GPUDevice)

class RotatingCubeScene(val context: WGPUContext) : AutoCloseable {
    var frame = 0
    private val resources = ResourceHolder()
    private val swapchainResources = ResourceHolder()
    private val frameResources = ResourceHolder()
    val engine = Engine(context.device)

    internal val device: GPUDevice
        get() = context.device

    internal val renderingContext: RenderingContext
        get() = context.renderingContext

    lateinit var projectionMatrix: Matrix4
    lateinit var renderPassDescriptor: RenderPassDescriptor
    lateinit var uniformBuffer: GPUBuffer
    lateinit var trianglePlanesBuffer: GPUBuffer
    lateinit var verticesBuffer: GPUBuffer
    lateinit var uiUniformsBuffer: GPUBuffer

    //    lateinit var uiQuadVerticesBuffer: GPUBuffer
    lateinit var uiInstancesBuffer: GPUBuffer

    var pos = Vector2F()
    var leftClickPressed = false
    fun onCursorMove(x: Double, y: Double) {
        if (leftClickPressed)
            pos = Vector2F(x, y).fromPxToScreen().toHyperbolic()
    }

    fun Vector2F.toHyperbolic(): Vector2F {
        val a = x * x + y * y
        return Vector2F(2 * x / (1 - a), 2 * y / (1 - a))
    }

    /** Transforms a position in pixels on screen to [-1, 1]^2 */
    fun Vector2F.fromPxToScreen(): Vector2F {
        val width = context.surface.width
        val height = context.surface.height
        return Vector2F(2 * x / width.toFloat() - 1, 1 - 2 * y / height.toFloat())
    }

    // Create dummy texture, as we manipulate immutable data and we need to assign a texture early
    val dummyTexture by lazy {
        device.createTexture(
            TextureDescriptor(
                size = Extent3D(1u, 1u),
                format = GPUTextureFormat.Depth24Plus,
                usage = setOf(GPUTextureUsage.RenderAttachment),
            )
        ).also { resources += it }
    }

    fun resize(width: UInt, height: UInt) = with(swapchainResources) {
        swapchainResources.close()
        println("New size is $width by $height")
        val aspect = width.toDouble() / height.toDouble()
        val fox = Angle.fromRadians((2 * PI) / 5)
        projectionMatrix = Matrix4.perspective(fox, aspect, 1.0, 100.0)


        val depthTexture = +device.createTexture(
            TextureDescriptor(
                size = Extent3D(renderingContext.width, renderingContext.height),
                format = GPUTextureFormat.Depth24Plus,
                usage = setOf(GPUTextureUsage.RenderAttachment),
            )
        )
        renderPassDescriptor = RenderPassDescriptor(
            colorAttachments = listOf(
                RenderPassColorAttachment(
                    view = +dummyTexture.createView(), // Assigned later
                    loadOp = GPULoadOp.Clear,
                    clearValue = Color(0.35, 0.35, 0.35, 1.0),
                    storeOp = GPUStoreOp.Store,
                )
            ),
            depthStencilAttachment = RenderPassDepthStencilAttachment(
                view = +depthTexture.createView(),
                depthClearValue = 1.0f,
                depthLoadOp = GPULoadOp.Clear,
                depthStoreOp = GPUStoreOp.Store
            )
        )
    }

    lateinit var hyperbolicPipeline: HyperbolicRenderingPipeline
    lateinit var uiPipeline: UiRenderingPipeline

    fun initialize() = context(resources, renderingContext, engine) {
        // Create a vertex buffer from the cube data.
        verticesBuffer = +device.createAndWriteBuffer(setOf(GPUBufferUsage.Vertex, GPUBufferUsage.CopyDst), Cube.vertices)
        uiInstancesBuffer = +device.createAndWriteBuffer(setOf(GPUBufferUsage.Storage, GPUBufferUsage.CopyDst), Cube.quadData)
        trianglePlanesBuffer = +device.createAndWriteBuffer(setOf(GPUBufferUsage.Storage, GPUBufferUsage.CopyDst), Cube.planes)
        uniformBuffer = +device.createBuffer(
            BufferDescriptor(
                size = 4uL * 16uL, // 4x4 matrix
                usage = setOf(GPUBufferUsage.Uniform, GPUBufferUsage.CopyDst)
            )
        )
        uiUniformsBuffer = +device.createAndWriteBuffer(setOf(GPUBufferUsage.Uniform, GPUBufferUsage.CopyDst), Cube.uiUniforms)
        hyperbolicPipeline = HyperbolicRenderingPipeline(uniformBuffer, trianglePlanesBuffer)

        val texture =runBlockingNoJs {
            PNG.read(Res.readBytes("files/font-hack-regular.png")).toBMP32().ints.asMemorySegment()
        }
        println(Cube.atlas)
        uiPipeline = UiRenderingPipeline(
            Cube.atlas, texture,
            uiUniformsBuffer,
            uiInstancesBuffer)
        resize(renderingContext.width, renderingContext.height)
    }


    fun AutoClosableContext.render() = with(frameResources) {
        frameResources.close()
        val transformationMatrix = getTransformationMatrix(
            frame / 100.0,
            projectionMatrix
        )

        Cube.updateVertices(pos.x, pos.y)
        Cube.recomputePlanes()
        Cube.uiUniforms.viewport { x = context.surface.width.toFloat() ; y = context.surface.height.toFloat() }
        device.queue.writeBuffer(verticesBuffer, 0u, Cube.vertices.segment.asArrayBuffer())
        device.queue.writeBuffer(trianglePlanesBuffer, 0u, Cube.planes.segment.asArrayBuffer())
        device.queue.writeBuffer(uiUniformsBuffer, 0u, Cube.uiUniforms.segment.asArrayBuffer())

        transformationMatrix.asArraybuffer {
            device.queue.writeBuffer(uniformBuffer, 0u, it)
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


        val commandBuffer = +device.encodeCommand {
            beginRenderPass(renderPassDescriptor) {
                setPipeline(hyperbolicPipeline.renderPipeline)
                setBindGroup(0u, hyperbolicPipeline.bindGroup)
                setVertexBuffer(0u, verticesBuffer)
                draw(Cube.vertices.count)
                setPipeline(uiPipeline.renderPipeline)
                setBindGroup(0u, uiPipeline.bindGroup)
                draw(6u, instanceCount = Cube.quadData.count)
                end()
            }
        }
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
        frameResources.close()
        swapchainResources.close()
        resources.close()
    }
}


