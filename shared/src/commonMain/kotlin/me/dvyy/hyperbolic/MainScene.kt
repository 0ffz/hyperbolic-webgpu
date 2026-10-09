package me.dvyy.hyperbolic

import io.ygdrasil.webgpu.Color
import korlibs.math.geom.Matrix4
import korlibs.math.geom.Vector2F
import korlibs.math.geom.Vector4F
import korlibs.math.geom.vec2
import me.dvyy.engine.buffers.StorageBuffer
import me.dvyy.engine.core.*
import me.dvyy.engine.helpers.times
import me.dvyy.engine.structs.Vec3fStruct
import me.dvyy.engine.structs.invoke
import me.dvyy.engine.structs.write
import me.dvyy.engine.ui.Colors
import me.dvyy.engine.ui.TinyGUI
import me.dvyy.engine.ui.UiMaterial
import me.dvyy.engine.ui.UiResources

sealed interface HyperbolicPrimitive {
    val normalCount: Int
    fun applyNormals(index: Int, storage: StorageBuffer<Vec3fStruct>)
    data class Point(val point: HyperbolicPoint) : HyperbolicPrimitive {
        override val normalCount: Int = 1
        override fun applyNormals(index: Int, storage: StorageBuffer<Vec3fStruct>) {
            storage.edit(index) { this(point) }
        }
    }

    data class Triangle(val a: HyperbolicPoint, val b: HyperbolicPoint, val c: HyperbolicPoint) : HyperbolicPrimitive {
        override val normalCount: Int = 3
        override fun applyNormals(index: Int, storage: StorageBuffer<Vec3fStruct>) {
            storage.edit {
                it[index](a)
                it[index + 1](b)
                it[index + 2](c)
            }
        }
    }
}

fun Scene.hyperbolicGeometryScene() {
    var transformationMatrix: Matrix4 = Matrix4.IDENTITY
    var invTransformationMatrix: Matrix4 = Matrix4.IDENTITY

    //TODO gpu buffer interface, takes struct as param, separate for uniforms and storage?
    val depthTarget = graph.depthTarget
    val colorTarget = graph.swapchainTarget
    val elements = mutableListOf<HyperbolicPrimitive>(
        HyperbolicPrimitive.Triangle(HyperbolicPoint(0f, 1f), HyperbolicPoint(-100f, -100f), HyperbolicPoint(1f, 0f)),
        HyperbolicPrimitive.Point(HyperbolicPoint(0f, 1f)),
    )
    val hyperbolicQuads = gpuResources.storageBuffer(HypQuad, 2).apply {
        edit {
            var index = 0
            elements.forEach { element ->
                it[index] {
                    normalStart = index
                    normalCount = element.normalCount
                    color(Colors.primary)
                }
                index++
            }

        }
//        edit(0) {
//            normalStart = 0
//            normalCount = 3
//
//        }
//        edit(1) {
//            normalStart = 3
//            normalCount = 1
//            color(Colors.red)
//        }
    }
    val triangleNormals = gpuResources.storageBuffer(Vec3fStruct, 6)
    val cameraUniforms = gpuResources.uniformBuffer(CameraUniforms)
    val hypUniforms = gpuResources.uniformBuffer(HyperbolicUniforms)

    val hyperbolicPoints = mutableListOf(
        HyperbolicPoint(0f, 1f), HyperbolicPoint(-100f, -100f), HyperbolicPoint(1f, 0f),
        HyperbolicPoint(0f, 1f)/*, HyperbolicPoint(-100f, 100f), HyperbolicPoint(1f, 0f),*/
    )

    var isDiskProj: Boolean = true
    fun projection() = if (isDiskProj) Projection.PoincareDisk else Projection.UpperHalfPlane

    fun updateVertices(index: Int, x: Float, y: Float) {
        if (index != -1) {
            hyperbolicPoints[index] = HyperbolicPoint(x, y)
        }
        val proj = projection()
        for (i in 0 until 1) {
            val bounds = proj.getBoundingRect(hyperbolicPoints[3 * i + 0], hyperbolicPoints[3 * i + 1], hyperbolicPoints[3 * i + 2])
            hyperbolicQuads.edit(i) {
                rect(bounds.min.x, bounds.min.y, bounds.width, bounds.height)
            }
        }
        hyperbolicQuads.edit(1) {
            val center=  proj.project(hyperbolicPoints[3])
            val topLeft = center.minus(Vector2F(0.1f, 0.1f))
            rect(topLeft.x, topLeft.y, 0.2f, 0.2f)
        }
    }
    // expects a single color target output
    val hypMaterial = HyperbolicMaterial.instance {
        camera set cameraUniforms
        uniforms set hypUniforms
        vertices set hyperbolicQuads
        planes set triangleNormals
    }

    val hypGeometry = Geometry.FromBuffers(6, instances = hyperbolicQuads.count)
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
            hyperbolicQuads.upload() //TODO this should be done automatically by render graph or something else?
            triangleNormals.upload()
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

    fun computeNormals() {
        triangleNormals.edit {
            for (i in 0 until 1/*hyperbolicQuads.count*/) {
                //TODO write out how this ensures inwards facing normals
                //TODO make sure these stay inwards if ever applying transformations
                val p0 = hyperbolicPoints[3 * i + 0]
                val p1 = hyperbolicPoints[3 * i + 1]
                val p2 = hyperbolicPoints[3 * i + 2]
                val n0 = p0 crossM p1
                val n1 = p1 crossM p2
                val n2 = p2 crossM p0
// n0 is unit-normalised, so the sign matches det(p0, p1, p2)
                val s = if (n0.dotM(p2.toVector()) < 0f) -1f else 1f
                it[3 * i + 0](n0 * s)
                it[3 * i + 1](n1 * s)
                it[3 * i + 2](n2 * s)
            }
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
    var clicked = 0
    var sliderValue = 0.25f
    var checked = false
    var dragValue = 0.1f
    onUpdate {
        gui.use {
            panel("View") {
                text("Projection: " + if (isDiskProj) "Disk" else "Plane")
                button("Toggle projection") {
                    clicked++
                    isDiskProj = !isDiskProj
                    updateVertices(-1, 0f, 0f)
                }
                sliderValue = slider("Value", sliderValue)
                checked = checkbox("Example checkbox", checked)
                section("Construction") {
                    Construction(elements)
                }
                dragValue = dragFloat("Test", dragValue)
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
        if (hyperbolicQuads.dirty) computeNormals()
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
            if (isLeftClick && !gui.wantsMouse) {
                val screenPos = cursorPos.fromPxToScreen()
                // TODO ensure inside poincare disk
                val proj = projection()
                val pos = proj.invProject(screenPos)
//                if (started) {
                val closestPoint = hyperbolicPoints.minByOrNull {
                    proj.project(it).distanceTo(screenPos)
                }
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

fun TinyGUI.Construction(list: List<HyperbolicPrimitive>) {
    list.forEach {
        horizontal {
            text("Element")
        }
    }
}