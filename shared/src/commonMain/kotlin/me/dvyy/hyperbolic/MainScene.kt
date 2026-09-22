package me.dvyy.hyperbolic

import io.ygdrasil.webgpu.Color
import korlibs.math.geom.*
import me.dvyy.engine.Time
import me.dvyy.engine.core.*
import me.dvyy.engine.helpers.times
import me.dvyy.engine.structs.Vec3fStruct
import me.dvyy.engine.ui.TinyGUI
import me.dvyy.engine.ui.UiResources
import me.dvyy.engine.ui.UiMaterial
import me.dvyy.memorysegment.invoke
import kotlin.random.Random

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

    val hyperbolicPoints = mutableListOf(HyperbolicPoint(0f, 1f), HyperbolicPoint(-100f, -100f), HyperbolicPoint(1f, 0f))

    fun updateVertices(index: Int, x: Float, y: Float) {
        if (index == -1) return
        hyperbolicPoints[index] = HyperbolicPoint(x, y)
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
    // expects a single color target output
    val hypMaterial = HyperbolicMaterial.instance {
        camera set cameraUniforms
        vertices set verticesBuffer
        planes set trianglePlanesBuffer
    }

    val hypGeometry = Geometry.FromBuffers(4, instances = 1)
    val uiBuffers = UiResources(resources, gpuResources)
    val uiMaterial = UiMaterial.instance {
        camera set cameraUniforms
        quads set uiBuffers.primitiveQuadData
        texture set uiBuffers.texture
        sampler set uiBuffers.sampler
    }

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
    graph.renderPass("UI Primitives") {
        write(colorTarget, LoadOp.Load) // overlay on existing
        writeDepth(depthTarget)
        uses(uiMaterial)
        execute { cmd ->
            uiBuffers.primitiveQuadData.upload()
            val uiPrimitiveGeometry = Geometry.FromBuffers(6, instances = uiBuffers.quadCount)
            cmd.draw(uiMaterial, uiPrimitiveGeometry)
        }
    }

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

    val gui = TinyGUI(uiBuffers, inputState = engine.inputState)
    var color = Color(1.0, 0.0, 0.0, 1.0)
    var clicked = 0
    var text = "Hello world!"
    onUpdate {
        gui.use {
            rect(Color(0.0, 1.0, 0.0, 1.0), Size2F(200f, 100f))
            rect(Color(0.0, 0.0, 1.0, 0.5), Size2F(100f, 100f))
            button(text, color) {
                color = Color(Random.nextDouble(), Random.nextDouble(), Random.nextDouble(), 1.0)
                clicked++
                text = "Clicked $clicked times"
            }
        }
        transformationMatrix = getTransformationMatrix()
        invTransformationMatrix = transformationMatrix.inverted()
        if (verticesBuffer.dirty) recomputePlanes()
        cameraUniforms.edit {
            matrix.write(invTransformationMatrix)
            viewport(windowSize.x.toFloat(), windowSize.y.toFloat())
        }
    }
    input {
        var selectedIndex: Int = -1
        onCursorClick {
            if(isLeftClick) {
                println("Clicked at $cursorPos!")
                gui.withClick(cursorPos.toFloat())
            }
        }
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


fun Vector2F.fromPoincareDisk(): HyperbolicPoint {
    val a = x * x + y * y
    return HyperbolicPoint(2 * x / (1 - a), 2 * y / (1 - a))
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


fun Vec3fStruct.crossM(a: HyperbolicPoint, b: HyperbolicPoint) {
    x = a.y * b.t - a.t * b.y
    y = a.t * b.x - a.x * b.t
    z = -(a.x * b.y - a.y * b.x)
}