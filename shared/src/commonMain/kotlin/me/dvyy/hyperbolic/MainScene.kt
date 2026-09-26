package me.dvyy.hyperbolic

import io.ygdrasil.webgpu.Color
import korlibs.math.geom.Matrix3
import korlibs.math.geom.Matrix4
import korlibs.math.geom.Vector2F
import korlibs.math.geom.Vector4F
import me.dvyy.engine.Time
import me.dvyy.engine.core.*
import me.dvyy.engine.helpers.times
import me.dvyy.engine.structs.*
import me.dvyy.engine.ui.TinyGUI
import me.dvyy.engine.ui.UiMaterial
import me.dvyy.engine.ui.UiResources
import me.dvyy.memorysegment.MemorySegment
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.sin
import kotlin.math.sinh

fun Scene.hyperbolicGeometryScene() {
    var transformationMatrix: Matrix4 = Matrix4.IDENTITY
    var invTransformationMatrix: Matrix4 = Matrix4.IDENTITY

    //TODO gpu buffer interface, takes struct as param, separate for uniforms and storage?
    val depthTarget = graph.depthTarget
    val colorTarget = graph.swapchainTarget
    val verticesBuffer = gpuResources.storageBuffer(TriangleVertex, 4).apply {
        edit(0) {
            position(-1f, -1f) //.point(0f, 1f)
            uv { x = 0f; y = 0f }
            planesIndex = 0
        }
        edit(1) {
            position(-1f, 1f) //(-100f, -100f)
            uv { x = 0f; y = 1f }
            planesIndex = 0
        }
        edit(2) {
            position(1f, -1f)
            uv { x = 1f; y = 0f }
            planesIndex = 0
        }
        edit(3) {
            position(1f, 1f)
            uv { x = 1f; y = 1f }
            planesIndex = 0
        }
    }
    val trianglePlanesBuffer = gpuResources.storageBuffer(TrianglePlanes, 1)
    val cameraUniforms = gpuResources.uniformBuffer(CameraUniforms)
    val hypUniforms = gpuResources.uniformBuffer(HyperbolicUniforms)

    val hyperbolicPoints = mutableListOf(HyperbolicPoint(0f, 1f), HyperbolicPoint(-100f, -100f), HyperbolicPoint(1f, 0f))

    var isDiskProj: Boolean = true
    fun projection() = if (isDiskProj) Projection.PoincareDisk else Projection.UpperHalfPlane

    fun updateVertices(index: Int, x: Float, y: Float) {
        if (index != -1) {
            hyperbolicPoints[index] = HyperbolicPoint(x, y)
        }
        val proj = projection()
        val bounds = proj.getBoundingRect(hyperbolicPoints[0], hyperbolicPoints[1], hyperbolicPoints[2])
        verticesBuffer.edit {
            this[0].position(bounds.min.x, bounds.min.y)
            this[1].position(bounds.min.x, bounds.max.y)
            this[2].position(bounds.max.x, bounds.min.y)
            this[3].position(bounds.max.x, bounds.max.y)
        }
    }
    // expects a single color target output
    val hypMaterial = HyperbolicMaterial.instance {
        camera set cameraUniforms
        uniforms set hypUniforms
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
            hypUniforms.upload()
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
        trianglePlanesBuffer.edit(0) {
            n0.crossM(hyperbolicPoints[0], hyperbolicPoints[1])
            n1.crossM(hyperbolicPoints[1], hyperbolicPoints[2])
            n2.crossM(hyperbolicPoints[2], hyperbolicPoints[0])
        }
    }

    /** Transforms a position in pixels on screen to [-1, 1]^2 */
    fun Vector2F.fromPxToScreen(): Vector2F {
        val width = engine.windowSize.x.toFloat()
        val height = engine.windowSize.y.toFloat()
        val uv = Vector2F(2 * x / width - 1, 1 - 2 * y / height) // maps to [-1, 1] x [-1, 1]
        // apply our transformation matrix on this result
        val transformed = invTransformationMatrix * Vector4F(uv.x, uv.y, 0f, 1f)
        return Vector2F(transformed.x, transformed.y)
    }

    val gui = TinyGUI(uiBuffers, inputState = engine.inputState)
    var color = Color(1.0, 0.0, 0.0, 1.0)
    var clicked = 0
    onUpdate {
        gui.use {
            panel("View") {
                text("Projection: " + if (isDiskProj) "Disk" else "Plane")
                button("Toggle projection") {
                    clicked++
                    isDiskProj = !isDiskProj
                    updateVertices(-1, 0f, 0f)
                }
            }
        }
//        val d = -0.5f * Time.gameTime.toFloat()
//        val start1 = HyperbolicPoint(100f, 100f)
//        val start2 = HyperbolicPoint(-100f, -1f)
//        val start3 = HyperbolicPoint(1f, -100f)
////        val transformation = Matrix3.fromRows(
////            cosh(d), 0f, sinh(d),
////            0f,      1f, 0f,
////            sinh(d), 0f, cosh(d)
////        )
//        val transformation = Matrix3.fromRows(
//            cos(d), -sin(d), 0f,
//            sin(d), cos(d), 0f,
//            0f, 0f, 1f
//        )
//        hyperbolicPoints[0] = transformation.times(start1.toVector()).toHyperbolic()
//        hyperbolicPoints[1] = transformation.times(start2.toVector()).toHyperbolic()
//        hyperbolicPoints[2] = transformation.times(start3.toVector()).toHyperbolic()
//        updateVertices(-1, 0f, 0f)
        hypUniforms.edit {
            
            projection = if (isDiskProj) 0 else 1
        }
        transformationMatrix = getTransformationMatrix(projection())
        invTransformationMatrix = transformationMatrix.inverted()
        if (verticesBuffer.dirty) recomputePlanes()
        cameraUniforms.edit {
            matrix.write(transformationMatrix)
            viewport(windowSize.x.toFloat(), windowSize.y.toFloat())
        }
    }
    input {
        var selectedIndex: Int = -1
        onCursorClick {
            if (isLeftClick) {
                println("Clicked at $cursorPos!")
                gui.withClick(cursorPos)
            }
        }
        onCursorMove {
//            if (released) selectedIndex = -1
            if (isLeftClick) {
                val screenPos = cursorPos.fromPxToScreen()
                // TODO ensure inside poincare disk
                val pos = projection().invProject(screenPos)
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

context(frame: FrameContext)
fun getTransformationMatrix(projection: Projection): Matrix4 {
    var viewMatrix = Matrix4.IDENTITY
    val ratio = frame.windowSize.x.toFloat() / frame.windowSize.y.toFloat()
    val scaleX = if (ratio >= 1f) 1f / ratio else 1f
    val scaleY = if (ratio >= 1f) 1f else ratio
    viewMatrix = viewMatrix.scaled(scaleX, scaleY, 1f, 1f)
    if (projection == Projection.UpperHalfPlane) viewMatrix = viewMatrix.translated(0, -1, 0)
    return (viewMatrix)
}


context(_: MemorySegment)
fun Ref<Vec3fStruct>.crossM(a: HyperbolicPoint, b: HyperbolicPoint) {
    x = a.y * b.t - a.t * b.y
    y = a.t * b.x - a.x * b.t
    z = -(a.x * b.y - a.y * b.x)
}