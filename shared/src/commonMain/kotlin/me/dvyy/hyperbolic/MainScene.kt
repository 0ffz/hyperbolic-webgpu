package me.dvyy.hyperbolic

import io.ygdrasil.webgpu.*
import korlibs.math.geom.*
import me.dvyy.engine.core.*
import me.dvyy.engine.core.LoadOp
import me.dvyy.engine.helpers.times
import me.dvyy.engine.structs.Vec3fStruct
import me.dvyy.memorysegment.invoke
import kotlin.math.acosh
import kotlin.math.max
import kotlin.math.sqrt

fun Scene.hyperbolicGeometryScene() {
    var transformationMatrix: Matrix4 = Matrix4.IDENTITY
    var invTransformationMatrix: Matrix4 = Matrix4.IDENTITY

    //TODO gpu buffer interface, takes struct as param, separate for uniforms and storage?
    val depthTarget = graph.depthTarget
    val colorTarget = graph.swapchainTarget
    val verticesBuffer = gpuResources.storageBuffer(TriangleVertex, 4).also {
        it[0] {
            position(-1f, -1f) //.point(0f, 1f)
            uv { x = 0f; y = 0f }
            planesIndex = 0
        }
        it[1] {
            position(-1f, 1f) //(-100f, -100f)
            uv { x = 0f; y = 1f }
            planesIndex = 0
        }
        it[2] {
            position(1f, -1f)
            uv { x = 1f; y = 0f }
            planesIndex = 0
        }
        it[3] {
            position(1f, 1f)
            uv { x = 1f; y = 1f }
            planesIndex = 0
        }
    }
    val trianglePlanesBuffer = gpuResources.storageBuffer(TrianglePlanes, 1)
    val cameraUniforms = gpuResources.uniformBuffer(CameraUniforms)

    val hyperbolicPoints = mutableListOf(hypPoint(0f, 1f), hypPoint(-100f, -100f), hypPoint(1f, 0f))

    fun updateVertices(index: Int, x: Float, y: Float) {
        if (index == -1) return
        hyperbolicPoints[index] = hypPoint(x, y)
        val minX = hyperbolicPoints.minOf { it.toPoincareDisk().x }
        val maxX = hyperbolicPoints.maxOf { it.toPoincareDisk().x }
        val minY = hyperbolicPoints.minOf { it.toPoincareDisk().y }
        val maxY = hyperbolicPoints.maxOf { it.toPoincareDisk().y }
        // bound vertices to cube
        //TODO handle cases where midpoints extend beyond each vertex position
        verticesBuffer[0].position(minX, minY)
        verticesBuffer[1].position(minX, maxY)
        verticesBuffer[2].position(maxX, minY)
        verticesBuffer[3].position(maxX, maxY)
    }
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
            verticesBuffer.upload() //TODO this should be done automatically by render graph or something else?
            trianglePlanesBuffer.upload()
            cameraUniforms.upload()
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

    fun recomputePlanes() {
        trianglePlanesBuffer.also {
            it[0] {
                n0.crossM(hyperbolicPoints[0], hyperbolicPoints[1])
                n1.crossM(hyperbolicPoints[1], hyperbolicPoints[2])
                n2.crossM(hyperbolicPoints[2], hyperbolicPoints[0])
            }
        }
    }

    /** Transforms a position in pixels on screen to [-1, 1]^2 */
    fun Vector2F.fromPxToScreen(): Vector2F {
        val width = 800 //TODO read frame here
        val height = 800
        val uv = Vector2F(2 * x / width.toFloat() - 1, 1 - 2 * y / height.toFloat()) // maps to [-1, 1] x [-1, 1]
        // apply our transformation matrix on this result
        val transformed = invTransformationMatrix * Vector4F(uv.x, uv.y, 0f, 1f)
        return Vector2F(transformed.x, transformed.y)
    }

    onUpdate {
        //TODO how should we pass window size to this context?
        transformationMatrix = getTransformationMatrix()
        invTransformationMatrix = transformationMatrix.inverted()
        if (verticesBuffer.dirty) recomputePlanes()
        cameraUniforms.edit {
            matrix.write(invTransformationMatrix)
//            viewport(windowSize.x.toFloat(), windowSize.y.toFloat())
        }
    }
    input {
        var selectedIndex: Int = -1
        onCursorMove {
//            if (released) selectedIndex = -1
            if (isLeftClick) {
                val screenPos = cursorPos.toFloat().fromPxToScreen()
                val mag = screenPos.magnitude.coerceAtMost(0.99f)
                val pos = (screenPos.normalized * mag).fromPoincareDisk() // ensure inside poincare disk
//                if (started) {
                    val closestPoint = hyperbolicPoints.minByOrNull { -it.dotM(pos) }
//                    val closestPoint = hyperbolicPoints.minBy {
//                        val screen = it.toPoincareDisk()
//                        screen.distanceTo(pos)
//                    }
                    selectedIndex = hyperbolicPoints.indexOf(closestPoint)
//                }
                updateVertices(selectedIndex, pos.x, pos.y)
            }
        }
    }
    updateVertices(0, -1f, 1f)
}

inline fun GPUCommandEncoder.renderPass(
    descriptor: GPURenderPassDescriptor,
    block: GPURenderPassEncoder.() -> Unit,
) = beginRenderPass(descriptor) {
    block()
    end()
}


fun Vector2F.fromPoincareDisk(): Vector3F {
    val a = x * x + y * y
    return hypPoint(2 * x / (1 - a), 2 * y / (1 - a))
}

fun Vector2F.fromUpperHalfPlane(): Vector2F {
    val a = x * x + y * y
    return Vector2F(x / y, (a - 1) / (2 * y))
}

context(frame: FrameContext)
fun getTransformationMatrix(): Matrix4 {
    var viewMatrix = Matrix4.IDENTITY
    val ratio = frame.windowSize.x.toFloat() / frame.windowSize.y.toFloat()
    viewMatrix = viewMatrix.translated(0, 0, 0).scaled(1f * ratio, 1f, 1f, 1f)
    return (viewMatrix)
}


fun hypPoint(x: Float, y: Float): Vector3F {
    return Vector3F(x, y, sqrt(x * x + y * y + 1f))
}

fun Vec3fStruct.crossM(a: Vector3F, b: Vector3F) {
    x = a.y * b.z - a.z * b.y
    y = a.z * b.x - a.x * b.z
    z = -(a.x * b.y - a.y * b.x)
}

/** Minkowski inner product: x1*x2 + y1*y2 - z1*z2 */
fun Vector3F.dotM(other: Vector3F): Float {
    return x * other.x + y * other.y - z * other.z
}
/** Exact geodesic distance in the hyperboloid model */
fun Vector3F.hyperbolicDistanceTo(other: Vector3F): Float {
    val coshD = -this.dotM(other)
    return acosh(max(1.0f, coshD))
}


fun Vector3F.toPoincareDisk(): Vector2F {
    return Vector2F(x / (z + 1.0), y / (z + 1.0))
}

fun Vector3F.toUpperHalfPlane(): Vector2F {
    return Vector2F(x / (z + y), 1 / (z - y))
}