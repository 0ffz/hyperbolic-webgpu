import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.snapshots.Snapshot
import io.ygdrasil.webgpu.*
import korlibs.image.format.PNG
import korlibs.io.async.runBlockingNoJs
import korlibs.math.geom.Angle
import korlibs.math.geom.Matrix4
import korlibs.math.geom.Vector2F
import korlibs.math.geom.Vector4F
import kotlinx.atomicfu.atomic
import me.dvyy.engine.compose.MinimalComposition
import me.dvyy.engine.core.resources.ResourceHolder
import me.dvyy.engine.core.resources.unaryPlus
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
    private val applyScheduled = atomic(false)
    private val snapshotHandle = Snapshot.registerGlobalWriteObserver {
        applyScheduled.compareAndSet(expect = false, update = true)
    }
//    val composition = MinimalComposition(
//        onNewFrame = {},
//        wrapContent = { it() },
//        createLayerNode = {},
//        removeLayerNode = {},
//        applierForNode = {}
//    )

    var pos = Vector2F()
    var leftClickPressed = false
    fun onCursorMove(x: Double, y: Double) {
        if (applyScheduled.compareAndSet(expect = true, update = false)) {
            Snapshot.sendApplyNotifications()
        }
        if (leftClickPressed) {
            val screenPos = Vector2F(x, y).fromPxToScreen()
            val mag = screenPos.magnitude.coerceAtMost(0.99f)
            pos = (screenPos.normalized * mag).fromPoincareDisk() // ensure inside poincare disk
        }
    }


    fun Vector2F.fromPoincareDisk(): Vector2F {
        val a = x * x + y * y
        return Vector2F(2 * x / (1 - a), 2 * y / (1 - a))
    }

    fun Vector2F.fromUpperHalfPlane(): Vector2F {
        val a = x * x + y * y
        return Vector2F(x / y, (a - 1) / (2 * y))
    }

    /** Transforms a position in pixels on screen to [-1, 1]^2 */
    fun Vector2F.fromPxToScreen(): Vector2F {
        val width = context.surface.width
        val height = context.surface.height
        val uv = Vector2F(2 * x / width.toFloat() - 1, 1 - 2 * y / height.toFloat()) // maps to [-1, 1] x [-1, 1]
        // apply our transformation matrix on this result
        val transformed = invTransformationMatrix * Vector4F(uv.x, uv.y, 0f, 1f)
        return Vector2F(transformed.x, transformed.y)
    }

    operator fun Matrix4.times(vector: Vector4F): Vector4F {
        return Vector4F(
            x = v00 * vector.x + v01 * vector.y + v02 * vector.z + v03 * vector.w,
            y = v10 * vector.x + v11 * vector.y + v12 * vector.z + v13 * vector.w,
            z = v20 * vector.x + v21 * vector.y + v22 * vector.z + v23 * vector.w,
            w = v30 * vector.x + v31 * vector.y + v32 * vector.z + v33 * vector.w
        )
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
        projectionMatrix = Matrix4.IDENTITY//.perspective(fox, aspect, 1.0, 100.0)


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

        val texture = runBlockingNoJs {
            PNG.read(Res.readBytes("files/font-gidole-regular.png")).toBMP32().ints.asMemorySegment()
        }
        println(Cube.atlas)
        uiPipeline = UiRenderingPipeline(
            Cube.atlas, texture,
            uiUniformsBuffer,
            uiInstancesBuffer
        )
        resize(renderingContext.width, renderingContext.height)
    }

    var transformationMatrix: Matrix4 = Matrix4.IDENTITY
    var invTransformationMatrix: Matrix4 = Matrix4.IDENTITY
    val composeFrameClock = BroadcastFrameClock()

    fun AutoClosableContext.render() = with(frameResources) {
        frameResources.close()
        transformationMatrix = getTransformationMatrix(
            frame / 100.0,
            projectionMatrix
        )
        invTransformationMatrix = transformationMatrix.inverted()

        Cube.updateVertices(pos.x, pos.y)
        Cube.recomputePlanes()
        Cube.uiUniforms.viewport { x = context.surface.width.toFloat(); y = context.surface.height.toFloat() }
        device.queue.writeBuffer(verticesBuffer, 0u, Cube.vertices.segment.asArrayBuffer())
        device.queue.writeBuffer(trianglePlanesBuffer, 0u, Cube.planes.segment.asArrayBuffer())
        device.queue.writeBuffer(uiUniformsBuffer, 0u, Cube.uiUniforms.segment.asArrayBuffer())

        transformationMatrix.copyToColumns().asArraybuffer {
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

    private fun getTransformationMatrix(angle: Double, projectionMatrix: Matrix4): Matrix4 {
        var viewMatrix = Matrix4.IDENTITY
        val surface = context.surface
        val ratio = surface.height.toFloat() / surface.width.toFloat()
        viewMatrix = viewMatrix.translated(0, 0, 0).scaled(1f * ratio, 1f, 1f, 1f)

//        viewMatrix = viewMatrix.rotated(
//            Angle.fromRadians(Angle.fromRadians(angle).sine),
//            Angle.fromRadians(Angle.fromRadians(angle).cosine),
//            Angle.fromRadians(0)
//        )

        return (projectionMatrix * viewMatrix)
    }

    override fun close() {
        frameResources.close()
        swapchainResources.close()
        resources.close()
    }
}


