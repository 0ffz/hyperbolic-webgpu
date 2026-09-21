import io.ygdrasil.webgpu.*
import korlibs.math.geom.Matrix4
import korlibs.math.geom.Vector2F
import me.dvyy.engine.core.FrameContext
import me.dvyy.engine.core.LoadOp
import me.dvyy.engine.core.Scene
import me.dvyy.engine.core.Geometry
import me.dvyy.engine.core.MaterialDefinition
import me.dvyy.engine.core.draw
import me.dvyy.engine.core.instance
import me.dvyy.engine.core.resources.ShaderDefinition
import me.dvyy.engine.core.set

/** Simple material that just renders a triangle without binding anything */
object SimpleMaterial : MaterialDefinition(
    vertexShader = ShaderDefinition(SimpleShader.vertexCode, SimpleShader.vertexEntryPoint),
    fragmentShader = ShaderDefinition(SimpleShader.fragmentCode, SimpleShader.fragmentEntryPoint),
    primitive = PrimitiveState(
        topology = GPUPrimitiveTopology.TriangleList,
        cullMode = GPUCullMode.None
    )
)

object HyperbolicMaterial : MaterialDefinition(
    vertexShader = ShaderDefinition(Shader.vertexCode, Shader.vertexEntryPoint),
    fragmentShader = ShaderDefinition(Shader.fragmentCode, Shader.fragmentEntryPoint),
    primitive = PrimitiveState(
        topology = GPUPrimitiveTopology.TriangleStrip,
        cullMode = GPUCullMode.None
    )
) {
    val camera = uniform(0, 0, CameraUniforms)
    val vertices = storage(0, 1, TriangleVertex)
    val planes = storage(1, 1, TrianglePlanes)
}
// object UiMaterial: MaterialDefinition


fun Scene.hyperbolicGeometryScene() {
    var transformationMatrix: Matrix4 = Matrix4.IDENTITY
    var invTransformationMatrix: Matrix4 = Matrix4.IDENTITY

    //TODO gpu buffer interface, takes struct as param, separate for uniforms and storage?
    val depthTarget = graph.depthTarget
    val colorTarget = graph.swapchainTarget
    val verticesBuffer = gpuResources.buffer(setOf(GPUBufferUsage.Storage, GPUBufferUsage.CopyDst), Cube.vertices)
    val trianglePlanesBuffer = gpuResources.buffer(setOf(GPUBufferUsage.Storage, GPUBufferUsage.CopyDst), Cube.planes)
    val cameraUniforms = gpuResources.buffer(setOf(GPUBufferUsage.Uniform, GPUBufferUsage.CopyDst), Cube.uiUniforms)

//    val uiInstancesBuffer = gpuResources.buffer(setOf(GPUBufferUsage.Storage, GPUBufferUsage.CopyDst), Cube.quadData)
//    val uniformBuffer = gpuResources.buffer(setOf(GPUBufferUsage.Uniform, GPUBufferUsage.CopyDst)) // size 4 * 16; 4x4 matrix
//    val fontAtlas = gpuResources.loadTexture("files/font-gidole-regular.png")

    // expects a single color target output
    val hypMaterial = HyperbolicMaterial.instance {
        camera set cameraUniforms
        vertices set verticesBuffer
        planes set trianglePlanesBuffer
    }

    val hypGeometry = Geometry.FromBuffers(4, instances = 1)
//    val uiGeometry = Geometry.FromBuffers(6)

    graph.renderPass("Hyperbolic geometry") {
        write(colorTarget, LoadOp.Clear(Color(0.35, 0.35, 0.35, 1.0)))
        writeDepth(depthTarget)
        uses(hypMaterial)
        execute { cmd -> // RenderPassDescriptor is created for us based on targets
            cmd.draw(hypMaterial, hypGeometry)
        }
    }

//    graph.renderPass("UI") {
//        write(colorTarget, LoadOp.Load) // overlay on existing
//        read(uiMaterial)
//        execute { cmd ->
//            cmd.draw(uiGeometry)
//                setPipeline(uiPipeline.renderPipeline)
//                setBindGroup(0u, uiPipeline.bindGroup)
//                draw(6u, instanceCount = Cube.quadData.count)
//        }
//    }

    onUpdate {
        //TODO how should we pass window size to this context?
        transformationMatrix = getTransformationMatrix()
        invTransformationMatrix = transformationMatrix.inverted()
        Cube.recomputePlanes()
        Cube.uiUniforms.viewport { x = windowSize.x.toFloat(); y = windowSize.y.toFloat() }

//        gpuResources.upload(verticesBuffer, Cube.vertices)
//        gpuResources.upload(trianglePlanesBuffer, Cube.planes)
//        gpuResources.upload(verticesBuffer, Cube.uiUniforms)
//
//        transformationMatrix.copyToColumns().asArraybuffer {
//            gpuResources.upload(uniformBuffer, 0u, it)
//        }
//        val colorView = gpuResources.resolve(colorTarget)
//        val depthView = gpuResources.resolve(depthTarget)
//        commands {
//            renderPass(renderPassDescriptor) {
//                //TODO
//            }
//        }
    }
    input {
//        onCursorMove {
//            if (isLeftClick) {
////                val screenPos = cursorPos.toFloat().fromPxToScreen()
////                val mag = screenPos.magnitude.coerceAtMost(0.99f)
////                val pos = (screenPos.normalized * mag).fromPoincareDisk() // ensure inside poincare disk
////                Cube.updateVertices(pos.x, pos.y)
//            }
//        }
    }
}

inline fun GPUCommandEncoder.renderPass(
    descriptor: GPURenderPassDescriptor,
    block: GPURenderPassEncoder.() -> Unit,
) = beginRenderPass(descriptor) {
    block()
    end()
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
//fun Vector2F.fromPxToScreen(): Vector2F {
//    val width = context.surface.width
//    val height = context.surface.height
//    val uv = Vector2F(2 * x / width.toFloat() - 1, 1 - 2 * y / height.toFloat()) // maps to [-1, 1] x [-1, 1]
//    // apply our transformation matrix on this result
//    val transformed = invTransformationMatrix * Vector4F(uv.x, uv.y, 0f, 1f)
//    return Vector2F(transformed.x, transformed.y)
//}

context(frame: FrameContext)
fun getTransformationMatrix(): Matrix4 {
    var viewMatrix = Matrix4.IDENTITY
    val ratio = frame.windowSize.x.toFloat() / frame.windowSize.y.toFloat()
    viewMatrix = viewMatrix.translated(0, 0, 0).scaled(1f * ratio, 1f, 1f, 1f)
    return (viewMatrix)
}
