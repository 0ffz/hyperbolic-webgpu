package me.dvyy.hyperbolic

import io.ygdrasil.webgpu.Color
import korlibs.math.geom.Vector2F
import me.dvyy.engine.core.Geometry
import me.dvyy.engine.core.LoadOp
import me.dvyy.engine.core.Scene
import me.dvyy.engine.core.draw
import me.dvyy.engine.structs.invoke
import me.dvyy.engine.structs.write
import me.dvyy.engine.ui.Colors
import me.dvyy.engine.ui.Tailwind
import me.dvyy.engine.ui.TinyGUI
import me.dvyy.engine.ui.UiRenderer
import me.dvyy.engine.ui.UiResources
import me.dvyy.hyperbolic.editor.Viewport
import me.dvyy.hyperbolic.editor.tools.Tool
import me.dvyy.hyperbolic.model.construction.Construction
import me.dvyy.hyperbolic.model.construction.Expression
import me.dvyy.hyperbolic.model.construction.PrimitiveHandle
import me.dvyy.hyperbolic.model.geometry.Lorentz
import me.dvyy.hyperbolic.model.geometry.Projection
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.Primitive
import me.dvyy.hyperbolic.render.ConstructionRenderer
import me.dvyy.hyperbolic.render.computeNormals
import me.dvyy.hyperbolic.render.SURFACE_NORMAL_COUNT
import me.dvyy.hyperbolic.render.eye
import me.dvyy.hyperbolic.render.forward
import me.dvyy.hyperbolic.render.projection
import me.dvyy.hyperbolic.render.right
import me.dvyy.hyperbolic.render.up
import me.dvyy.hyperbolic.render.structs.*
import me.dvyy.hyperbolic.ui.constructionPanel
import me.dvyy.hyperbolic.ui.toolPanel
import me.dvyy.hyperbolic.ui.viewPanel
import kotlin.math.PI

private const val ORBIT_RADIANS_PER_PX = 0.008f

fun Scene.hyperbolicGeometryScene() {
    val viewport = Viewport()

    //TODO gpu buffer interface, takes struct as param, separate for uniforms and storage?
    val depthTarget = graph.depthTarget
    val colorTarget = graph.swapchainTarget
    val construction = Construction().apply {
        val triangle = triangle(freePoint(), freePoint(), freePoint())
        freePoint()
        add("ccw", Expression.TriangleTransform(triangle, Lorentz.originRotation(PI.toFloat() / 4) * Lorentz.yAxisTranslation(1f)))
        add("cw", Expression.TriangleTransform(triangle, Lorentz.inverse(Lorentz.originRotation(PI.toFloat() / 4)) * Lorentz.yAxisTranslation(1f)))
        clearHistory()
    }
    var instanceCount = 0
    val cameraUniforms = gpuResources.uniformBuffer(CameraUniforms)
    val uiRenderer = UiRenderer(cameraUniforms, UiResources(gpuResources, resources))
    val constructionRenderer = ConstructionRenderer(cameraUniforms, gpuResources, resources)

    graph.renderPass("Hyperbolic geometry") {
        write(colorTarget, LoadOp.Clear(Color(0.35, 0.35, 0.35, 1.0)))
        writeDepth(depthTarget)
        uses(constructionRenderer.hypMaterial)
        execute { cmd -> // RenderPassDescriptor is created for us based on targets
            constructionRenderer.hyperbolicQuads.upload() //TODO this should be done automatically by render graph or something else?
            constructionRenderer.triangleNormals.upload()
            cameraUniforms.upload()
            constructionRenderer.hypUniforms.upload()
            val hypGeometry = Geometry.FromBuffers(6, instances = instanceCount)
            cmd.draw(constructionRenderer.hypMaterial, hypGeometry)
        }
    }
    graph.renderPass("UI Primitives") {
        write(colorTarget, LoadOp.Load) // overlay on existing
        writeDepth(depthTarget)
        uses(uiRenderer.material)
        execute { cmd ->
            uiRenderer.buffers.primitiveQuadData.upload()
            val uiPrimitiveGeometry = Geometry.FromBuffers(6, instances = uiRenderer.buffers.quadCount)
            cmd.draw(uiRenderer.material, uiPrimitiveGeometry)
        }
    }

    /** Closest point within [radius] pixels of [px], measured on screen so far-away points stay grabbable. */
    fun pointNear(px: Vector2F, radius: Float = 24f): PrimitiveHandle<HyperbolicPoint>? {
        var closest: PrimitiveHandle<HyperbolicPoint>? = null
        var closestDist = radius
        construction.forEach<HyperbolicPoint> { handle, _, point ->
            val dist = viewport.hyperbolicToPx(point).distanceTo(px)
            if (dist <= closestDist) {
                closest = handle
                closestDist = dist
            }
        }
        return closest
    }

    val gui = TinyGUI(uiRenderer.buffers, inputState = engine.inputState)
    var currentTool = Tool.Point
    val selectedPoints = mutableListOf<PrimitiveHandle<HyperbolicPoint>>()
    /** Point being dragged on the canvas, from mouse press until release. */
    var dragCallback: ((HyperbolicPoint) -> Unit)? = null
    /** Cursor position last frame while orbiting the 3D camera with right click held. */
    var orbitFrom: Vector2F? = null
    onUpdate {
        viewport.update(windowSize)
        // Orbit before building quads so their bounds use this frame's camera
        val camera3d = viewport.projection as? Projection.Hyperboloid
        val cursor = engine.inputState.cursorPos
        if (camera3d != null && engine.inputState.isRightClick) {
            orbitFrom?.let { from ->
                // Dragging right turns the surface right, dragging down looks from further above
                camera3d.orbit(-(cursor.x - from.x) * ORBIT_RADIANS_PER_PX, (cursor.y - from.y) * ORBIT_RADIANS_PER_PX)
            }
            orbitFrom = cursor
        } else orbitFrom = null
        construction.build()
        val primitives = construction.primitives
        // In 3D the hyperboloid surface is drawn as a full-screen quad first, so shapes blend on top of it
        val surfaceCount = if (viewport.projection is Projection.Hyperboloid) 1 else 0
        constructionRenderer.hyperbolicQuads.edit {
            var index = 0
            var normalIndex = 0
            if (surfaceCount == 1) it[index++] {
                normalStart = 0
                normalCount = SURFACE_NORMAL_COUNT
                color(Tailwind.zinc.s300)
                rect(-100f, -100f, 200f, 200f)
            }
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
        val proj = viewport.projection
        var i = surfaceCount
        construction.primitives.forEach { primitive ->
            when (primitive) {
                is HyperbolicPoint -> {
                    constructionRenderer.hyperbolicQuads.edit(i) {
                        val center = proj.project(primitive)
                        val topLeft = center.vec.minus(Vector2F(0.1f, 0.1f))
                        rect(topLeft.x, topLeft.y, 0.2f, 0.2f)
                    }
                }

                is Primitive.Triangle -> {
                    val bounds = proj.getBoundingRect(primitive.a, primitive.b, primitive.c)
                    constructionRenderer.hyperbolicQuads.edit(i) {
                        rect(bounds.min.x, bounds.min.y, bounds.width, bounds.height)
                    }
                }
            }
            i++
        }

        gui.use {
            viewPanel(viewport)
            panel("Construction") {
                constructionPanel(construction)
            }
            panel("Tools") {
                toolPanel(currentTool, onChangeTool = { currentTool = it })
            }
        }
        // Canvas interaction runs after the GUI so it only sees clicks the GUI didn't take
        // Note: This is only ever not null at the start of a click, not while dragging
        gui.unhandledClick?.let { click ->
            when (currentTool) {
                // Dragging the new point right away lets press-and-drag place it where the mouse is released
                Tool.Move -> {
                    val point = pointNear(click) ?: return@let
                    dragCallback = { pos -> construction.set(point, pos) }
                }

                Tool.MoveTriangle -> {
                    val dragStartLocation = viewport.pxToHyperbolic(click)
                    var handle: PrimitiveHandle<*>? = null
                    construction.forEach<Primitive.Triangle> { h, name, constructed ->
                        handle = h
                    }
                    if (handle == null) return@let
                    val originalState = construction.state
                    dragCallback = callback@{ pos ->
                        val transformation = Lorentz.translation(dragStartLocation, pos)
                        construction.applyTransform(handle,originalState, transformation)
                    }
                }

                Tool.Point -> construction.freePoint(viewport.pxToHyperbolic(click))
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
            val currPos = viewport.pxToHyperbolic(input.cursorPos)
            it(currPos)
            if(!input.isLeftClick) dragCallback = null
        }
        // Everything done during one press (placing a point and dragging it, scrubbing a dragFloat, ...)
        // becomes a single undo step once the mouse is released
        if (!engine.inputState.isLeftClick) construction.commit()

        constructionRenderer.hypUniforms.edit {
            projection = when (val proj = viewport.projection) {
                Projection.PoincareDisk -> 0
                Projection.UpperHalfPlane -> 1
                is Projection.Hyperboloid -> {
                    eye(proj.eye.x, proj.eye.y, proj.eye.z, proj.tMax)
                    right(proj.right.x, proj.right.y, proj.right.z, 0f)
                    up(proj.up.x, proj.up.y, proj.up.z, 0f)
                    forward(proj.forward.x, proj.forward.y, proj.forward.z, proj.focalLength)
                    2
                }
            }
        }
        // Projection may have been toggled by the GUI this frame
        viewport.update(windowSize)
        if (constructionRenderer.hyperbolicQuads.dirty) computeNormals(construction, constructionRenderer.triangleNormals)
        cameraUniforms.edit {
            matrix.write(viewport.matrix)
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
                // TODO ensure inside poincare disk
                val pos = viewport.pxToHyperbolic(cursorPos)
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


