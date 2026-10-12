package me.dvyy.hyperbolic

import io.ygdrasil.webgpu.Color
import korlibs.math.geom.Matrix3
import korlibs.math.geom.Matrix4
import korlibs.math.geom.Vector2F
import korlibs.math.geom.Vector4F
import me.dvyy.engine.core.*
import me.dvyy.engine.helpers.times
import me.dvyy.engine.structs.Vec3fStruct
import me.dvyy.engine.structs.invoke
import me.dvyy.engine.structs.write
import me.dvyy.engine.ui.ButtonColors
import me.dvyy.engine.ui.Colors
import me.dvyy.engine.ui.TinyGUI
import me.dvyy.engine.ui.UiMaterial
import me.dvyy.engine.ui.UiResources
import me.dvyy.engine.ui.icons.Lucide
import me.dvyy.hyperbolic.construction.Constructed
import me.dvyy.hyperbolic.construction.Construction
import me.dvyy.hyperbolic.construction.HyperbolicPrimitive
import me.dvyy.hyperbolic.construction.ShapeHandle
import me.dvyy.hyperbolic.structs.CameraUniforms
import me.dvyy.hyperbolic.structs.HypQuad
import me.dvyy.hyperbolic.structs.color
import me.dvyy.hyperbolic.structs.matrix
import me.dvyy.hyperbolic.structs.normalCount
import me.dvyy.hyperbolic.structs.normalStart
import me.dvyy.hyperbolic.structs.rect
import me.dvyy.hyperbolic.structs.viewport
import kotlin.jvm.JvmInline

/** Tools selectable from the "Tools" section. */
enum class Tool(val label: String) {
    Move("${Lucide.Move} Move"),
    MoveTriangle("${Lucide.Move} Move Triangle"),
    Point("${Lucide.CircleDot} Point"),
    Triangle("${Lucide.TriangleRight} Triangle"),
}

fun Scene.hyperbolicGeometryScene() {
    var transformationMatrix: Matrix4 = Matrix4.IDENTITY
    var invTransformationMatrix: Matrix4 = Matrix4.IDENTITY

    //TODO gpu buffer interface, takes struct as param, separate for uniforms and storage?
    val depthTarget = graph.depthTarget
    val colorTarget = graph.swapchainTarget
//    val primitives = mutableListOf<HyperbolicPrimitive>(
//        HyperbolicPrimitive.Triangle(HyperbolicPoint(0f, 1f), HyperbolicPoint(-100f, -100f), HyperbolicPoint(1f, 0f)),
//        HyperbolicPrimitive.Point(HyperbolicPoint(0f, 1f)),
//    )
    val construction = Construction().apply {
        triangle(point(), point(), point())
        // Spare point to drag into the triangle's slots
        point()
        clearHistory()
    }
    val hyperbolicQuads = gpuResources.storageBuffer(HypQuad, 128)
    val triangleNormals = gpuResources.storageBuffer(Vec3fStruct, 128)
    val cameraUniforms = gpuResources.uniformBuffer(CameraUniforms)
    val hypUniforms = gpuResources.uniformBuffer(HyperbolicUniforms)

    var isDiskProj: Boolean = true
    fun projection() = if (isDiskProj) Projection.PoincareDisk else Projection.UpperHalfPlane

    // expects a single color target output
    val hypMaterial = HyperbolicMaterial.instance {
        camera set cameraUniforms
        uniforms set hypUniforms
        vertices set hyperbolicQuads
        planes set triangleNormals
    }

    var instanceCount = 0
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
            val hypGeometry = Geometry.FromBuffers(6, instances = instanceCount)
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
        triangleNormals.edit { normals ->
            var normalIndex = 0
            construction.primitives.forEach { shape ->
                if(shape is HyperbolicPrimitive.Triangle) {
                    //TODO write out how this ensures inwards facing normals
                    //TODO make sure these stay inwards if ever applying transformations
                    val p0 = shape.a
                    val p1 = shape.b
                    val p2 = shape.c
                    val n0 = p0 crossM p1
                    val n1 = p1 crossM p2
                    val n2 = p2 crossM p0
// n0 is unit-normalised, so the sign matches det(p0, p1, p2)
                    val s = if (n0.dotM(p2.toVector()) < 0f) -1f else 1f
                    normals[normalIndex + 0](n0 * s)
                    normals[normalIndex + 1](n1 * s)
                    normals[normalIndex + 2](n2 * s)
                }
                normalIndex += shape.normalCount
            }
        }
    }

    /** Transforms a position in pixels on screen to [-1, 1]^2 */
    fun Vector2F.fromPxToScreen(): ScreenPos {
        val width = engine.windowSize.x.toFloat()
        val height = engine.windowSize.y.toFloat()
        val uv = Vector2F(2 * x / width - 1, 1 - 2 * y / height) // maps to [-1, 1] x [-1, 1]
        // apply our transformation matrix on this result
        val transformed = invTransformationMatrix * Vector4F(uv.x, uv.y, 0f, 1f)
        return ScreenPos(Vector2F(transformed.x, transformed.y))
    }

    /** Inverse of [fromPxToScreen]. */
    fun ScreenPos.fromScreenToPx(): Vector2F {
        val width = engine.windowSize.x.toFloat()
        val height = engine.windowSize.y.toFloat()
        val uv = transformationMatrix * Vector4F(vec.x, vec.y, 0f, 1f)
        return Vector2F((uv.x + 1) / 2 * width, (1 - uv.y) / 2 * height)
    }

    /** Closest point within [radius] pixels of [px], measured on screen so far-away points stay grabbable. */
    fun pointNear(px: Vector2F, radius: Float = 24f): ShapeHandle? {
        val proj = projection()
        var closest: ShapeHandle? = null
        var closestDist = radius
        construction.forEach { handle, _, constructed ->
            if (constructed !is Constructed.Point) return@forEach
            val dist = proj.project(constructed.point).fromScreenToPx().distanceTo(px)
            if (dist <= closestDist) {
                closest = handle
                closestDist = dist
            }
        }
        return closest
    }

    val gui = TinyGUI(uiBuffers, inputState = engine.inputState)
    var clicked = 0
    var sliderValue = 0.25f
    var checked = false
    var currentTool = Tool.Point
    val selectedPoints = mutableListOf<ShapeHandle>()
    /** Point being dragged on the canvas, from mouse press until release. */
    var dragCallback: ((HyperbolicPoint) -> Unit)? = null
    var triangleDragStart: HyperbolicPrimitive.Triangle? = null
    onUpdate {
        construction.build()
        val primitives = construction.primitives
        hyperbolicQuads.edit {
            var index = 0
            var normalIndex = 0
            primitives.forEach { element ->
                it[index] {
                    normalStart = normalIndex
                    normalCount = element.normalCount
                    color(Colors.primary)
                }
                index++
                normalIndex += element.normalCount
            }
            instanceCount = index
        }
//        fun updateVertices(index: Int, x: Float, y: Float) {
//            if (index != -1) {
//                hyperbolicPoints[index] = HyperbolicPoint(x, y)
//            }
//        }
//        if (hyperbolicQuads.dirty) {
            val proj = projection()
            // Triangles
//            for (i in 0 until 3) {
//                val bounds = proj.getBoundingRect(hyperbolicPoints[3 * i + 0], hyperbolicPoints[3 * i + 1], hyperbolicPoints[3 * i + 2])
//                hyperbolicQuads.edit(i) {
//                    rect(bounds.min.x, bounds.min.y, bounds.width, bounds.height)
//                }
//            }
            // Points
        var i = 0
        construction.primitives.forEach { primitive ->
            when (primitive) {
                is HyperbolicPrimitive.Point -> {
                    hyperbolicQuads.edit(i) {
                        val center = proj.project(primitive.point)
                        val topLeft = center.vec.minus(Vector2F(0.1f, 0.1f))
                        rect(topLeft.x, topLeft.y, 0.2f, 0.2f)
                    }
                }

                is HyperbolicPrimitive.Triangle -> {
                    val bounds = proj.getBoundingRect(primitive.a, primitive.b, primitive.c)
                    hyperbolicQuads.edit(i) {
                        rect(bounds.min.x, bounds.min.y, bounds.width, bounds.height)
                    }
                }
            }
            i++
        }

        gui.use {
            panel("View") {
                text("Projection: " + if (isDiskProj) "Disk" else "Plane")
                button("Toggle projection") {
                    clicked++
                    isDiskProj = !isDiskProj
//                    TODO updateVertices(-1, 0f, 0f)
                }
                slider("Value", sliderValue) { sliderValue = it }
                checkbox("Example checkbox", checked) { checked = it }
                section("Construction") {
                    horizontal {
                        button("${Lucide.Undo} Undo") { construction.undo() }
                        button("${Lucide.Redo} Redo") { construction.redo() }
                    }
                    Construction(construction)
                }
                section("Tools") {
                    for (tool in Tool.entries) {
                        withButtonColors(if (tool == currentTool) ButtonColors.primary else ButtonColors.gray) {
                            button(tool.label) { currentTool = tool }
                        }
                    }
                }
            }
        }
        // Canvas interaction runs after the GUI so it only sees clicks the GUI didn't take
        // Note: This is only ever not null at the start of a click, not while dragging
        gui.unhandledClick?.let { click ->
            when (currentTool) {
                // Dragging the new point right away lets press-and-drag place it where the mouse is released
                Tool.Move -> {
                    val point = pointNear(click) ?: return@let
                    dragCallback = { pos -> construction.setPoint(point, pos) }
                }

                Tool.MoveTriangle -> {
                    val dragStartLocation = projection().invProject(click.fromPxToScreen())
                    var handle: ShapeHandle? = null
                    construction.forEach { h, name, constructed -> if (constructed is Constructed.Triangle) handle = h }
                    if (handle == null) return@let
                    val triangle = construction.getTriangle(handle) ?: return@let
                    dragCallback = callback@{ pos ->
                        val transformation = translation(dragStartLocation, pos)
                        val translated = HyperbolicPrimitive.Triangle(
                            transformation.times(triangle.a.toVector()).toHyperbolic(),
                            transformation.times(triangle.b.toVector()).toHyperbolic(),
                            transformation.times(triangle.c.toVector()).toHyperbolic(),
                        )
                        construction.setTriangle(handle, translated)
                    }
                }
                Tool.Point -> construction.point(proj.invProject(click.fromPxToScreen()))
                Tool.Triangle -> {
                    val nearby = pointNear(click) ?: return@let
                    selectedPoints += nearby
                    println(selectedPoints)
                    if(selectedPoints.size == 3) {
                        val (a,b,c) = selectedPoints
                        construction.triangle(a,b,c)
                        selectedPoints.clear()
                    }
                }
            }
            if(currentTool != Tool.Triangle) selectedPoints.clear()
        }
        val input = engine.inputState
        dragCallback?.let {
            val currPos = proj.invProject(input.cursorPos.fromPxToScreen())
            it(currPos)
            if(!input.isLeftClick) dragCallback = null
        }
        // Everything done during one press (placing a point and dragging it, scrubbing a dragFloat, ...)
        // becomes a single undo step once the mouse is released
        if (!engine.inputState.isLeftClick) construction.commit()
//        val start1 = HyperbolicPoint(100f, 100f)
//        val start2 = HyperbolicPoint(-100f, -1f)
//        val start3 = HyperbolicPoint(1f, -100f)
////        val transformation = Matrix3.fromRows(
////            cosh(d), 0f, sinh(d),
////            0f,      1f, 0f,
////            sinh(d), 0f, cosh(d)
////        )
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
        onKeyPress { press ->
            if (press.primary && press.key == "z") {
                if (press.shift) construction.redo() else construction.undo()
            }
        }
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
//                val closestPoint = hyperbolicPoints.minByOrNull {
//                    proj.project(it).distanceTo(screenPos)
//                }
//                    val closestPoint = hyperbolicPoints.minBy {
//                        val screen = it.toPoincareDisk()
//                        screen.distanceTo(pos)
//                    }
//                selectedIndex = hyperbolicPoints.indexOf(closestPoint)
//                }
//             TODO   updateVertices(selectedIndex, pos.x, pos.y)
            }
        }
    }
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

fun TinyGUI.Construction(construction: Construction) {
    construction.forEach { handle, name, constructed ->
        withId(name) {
            horizontal {
                val icon = when(constructed) {
                    is Constructed.Triangle -> Lucide.TriangleRight
                    is Constructed.Point -> Lucide.CircleDot
                }
                text("$icon $name: ", alignToFrame = true)
                when (constructed) {
                    is Constructed.Point -> {
                        // Only points are drag sources, so slots only ever receive point handles
                        dragSource(name, handle)
                        val pt = constructed.point
                        dragFloat("x", pt.x, onValueChanged = { construction.setPoint(handle, pt.copy(x = it)) })
                        dragFloat("y", pt.y, onValueChanged = { construction.setPoint(handle, pt.copy(y = it)) })
                    }

                    is Constructed.Triangle -> {
                        pointSlot(construction, constructed.a) { construction[handle] = constructed.copy(a = it) }
                        pointSlot(construction, constructed.b) { construction[handle] = constructed.copy(b = it) }
                        pointSlot(construction, constructed.c) { construction[handle] = constructed.copy(c = it) }
                    }
                }
                withButtonColors(ButtonColors.gray) {
                    button(Lucide.X.toString()) {
                        construction.remove(handle)
                    }
                }
            }
        }
    }
}

/** Boxed point name that other points can be dragged onto to replace it. */
private inline fun TinyGUI.pointSlot(construction: Construction, current: ShapeHandle, onChange: (ShapeHandle) -> Unit) {
    padding { text(construction.nameOf(current)) }
    drawRect(lastItemPos, lastItemSize, Colors.transparent, Colors.backgroundBorder, 2f)
    dropTarget(onChange)
}

@JvmInline
value class ScreenPos(val vec: Vector2F)

/**
 * TODO this is llm-generated as a placeholder, finish writing out in report first then rewrite this to the method I find there.
 *
 * Lorentz transformation (a pure boost along the geodesic) mapping [from] onto [to].
 *
 * With <a, b> the Minkowski product (signature +,+,-) and s = from + to:
 *   M v = v - 2 <from, v> to + <s, v> s / (1 - <from, to>)
 * Check: M from = from + 2 to - s = to.
 */
fun translation(from: HyperbolicPoint, to: HyperbolicPoint): Matrix3 {
    val p = from.toVector()
    val q = to.toVector()
    val s = p + q
    val k = 1f / (1f - (from dotM to))
    // <p, .> and <s, .> as row vectors: the metric flips the sign of the last component
    val jp = floatArrayOf(p.x, p.y, -p.z)
    val js = floatArrayOf(s.x, s.y, -s.z)
    val qa = floatArrayOf(q.x, q.y, q.z)
    val sa = floatArrayOf(s.x, s.y, s.z)
    val m = FloatArray(9)
    for (i in 0 until 3) for (j in 0 until 3) {
        m[i * 3 + j] = (if (i == j) 1f else 0f) - 2f * qa[i] * jp[j] + k * sa[i] * js[j]
    }
    return Matrix3.fromRows(
        m[0], m[1], m[2],
        m[3], m[4], m[5],
        m[6], m[7], m[8],
    )
}