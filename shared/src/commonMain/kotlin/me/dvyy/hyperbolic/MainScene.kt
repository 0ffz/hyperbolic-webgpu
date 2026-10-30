package me.dvyy.hyperbolic

import io.ygdrasil.webgpu.Color
import korlibs.math.geom.Vector2F
import me.dvyy.engine.core.Geometry
import me.dvyy.engine.core.LoadOp
import me.dvyy.engine.core.Scene
import me.dvyy.engine.core.draw
import me.dvyy.engine.structs.invoke
import me.dvyy.engine.structs.write
import me.dvyy.engine.ui.TinyGUI
import me.dvyy.engine.ui.UiRenderer
import me.dvyy.engine.ui.UiResources
import me.dvyy.generated.shaders.*
import me.dvyy.hyperbolic.editor.Viewport
import me.dvyy.hyperbolic.editor.ndc
import me.dvyy.hyperbolic.editor.px
import me.dvyy.hyperbolic.editor.tools.Tool
import me.dvyy.hyperbolic.model.construction.Construction
import me.dvyy.hyperbolic.model.construction.Var
import me.dvyy.hyperbolic.model.construction.Expressions
import me.dvyy.hyperbolic.model.construction.Expressions.invoke
import me.dvyy.hyperbolic.model.construction.Literal
import me.dvyy.hyperbolic.model.construction.lit
import me.dvyy.hyperbolic.model.geometry.LorentzMatrix
import me.dvyy.hyperbolic.model.geometry.Projection
import me.dvyy.hyperbolic.model.geometry.Px
import me.dvyy.hyperbolic.model.geometry.Vec2
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.Primitive
import me.dvyy.hyperbolic.render.ConstructionRenderer
import me.dvyy.hyperbolic.render.projection
import me.dvyy.hyperbolic.ui.constructionPanel
import me.dvyy.hyperbolic.ui.toolPanel
import me.dvyy.hyperbolic.ui.viewPanel
import kotlin.math.abs

fun Scene.hyperbolicGeometryScene() {
    val viewport = Viewport()

    //TODO gpu buffer interface, takes struct as param, separate for uniforms and storage?
    val depthTarget = graph.depthTarget
    val colorTarget = graph.swapchainTarget
    val construction = Construction().apply {

//        val triangle = triangle(freePoint(), freePoint(HyperbolicPoint(1f, 0f)), freePoint(HyperbolicPoint(0f, 1f)))
        val circleCenter = freePoint(HyperbolicPoint(-1f, -1f))
        //TODO possible to make type safe here?
        add("circle", Expressions.circleWithRadius(circleCenter, 1f.lit))
        add("circle", Expressions.circleWithRadius(circleCenter, 2f.lit))
        add("circle", Expressions.circleWithRadius(circleCenter, 3f.lit))
        add("circle", Expressions.circleWithRadius(circleCenter, 4f.lit))
        add("geodesic", Expressions.geodesicThroughPoints(freePoint(HyperbolicPoint(1f, 0f)), freePoint()))
        clearHistory()
    }
    val cameraUniforms = gpuResources.uniformBuffer(Camera)
    val uiRenderer = UiRenderer(cameraUniforms, UiResources(gpuResources, resources))
    val constructionRenderer = ConstructionRenderer(cameraUniforms, construction, viewport, gpuResources, resources)

    graph.renderPass("Hyperbolic geometry") {
        write(colorTarget, LoadOp.Clear(Color(0.35, 0.35, 0.35, 1.0)))
        writeDepth(depthTarget)
        uses(constructionRenderer.hypMaterial)
        execute { cmd -> // RenderPassDescriptor is created for us based on targets
            constructionRenderer.hyperbolicQuads.upload() //TODO this should be done automatically by render graph or something else?
            constructionRenderer.primitiveData.upload()
            cameraUniforms.upload()
            constructionRenderer.hypUniforms.upload()
            val hypGeometry = constructionRenderer.geometry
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
    fun pointNear(px: Vec2<Px>, radius: Float = 24f): Var<HyperbolicPoint>? {
        var closest: Var<HyperbolicPoint>? = null
        var closestDist = radius
        construction.forEach<HyperbolicPoint> { handle, _, point ->
            val dist = viewport.hyperbolicToPx(point).vec.distanceTo(px.vec)
            if (dist <= closestDist) {
                closest = handle
                closestDist = dist
            }
        }
        return closest
    }

    val gui = TinyGUI(uiRenderer.buffers, inputState = engine.inputState)
    var currentTool = Tool.Point

    /** Point being dragged on the canvas, from mouse press until release. */
    var dragCallback: ((HyperbolicPoint) -> Unit)? = null
    onUpdate {
        viewport.update(windowSize)
        construction.build()
        constructionRenderer.updateConstructionBuffers()

        context(viewport) {
            gui.use {
                withFont(fonts.math, 24f) {
                    construction.forEach<Primitive> { handle, name, constructed ->
                        when (constructed) {
                            is HyperbolicPoint -> {
                                val pos = viewport.projection.toWorld(constructed).ndc.px.vec + Vector2F(5f, 5f)
                                drawText(pos, name)
                            }

                            else -> {}
                        }
                    }
                }
                cursor = Vector2F(0, 0)
                viewPanel(viewport)
                constructionPanel(construction)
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
                        val dragStartLocation = viewport.pxToHyperbolic(click) ?: return@let
                        val clickHyp = viewport.pxToHyperbolic(click) ?: return@let
                        var handle: Var<*>? = pointNear(click)
                        var minDist = Float.MAX_VALUE
                        // Point near always takes priority, if none were found then find closest SDF
                        if (handle == null) construction.forEach<Primitive> { h, name, constructed ->
                            val dist = constructed.signedDistance(clickHyp)
                            if (abs(dist) < minDist && dist > -0.1f) { //TODO hardcoded constant
                                handle = h
                                minDist = abs(dist)
                            }
                        }
                        //TODO handle drag of entire plane when no shape found
                        if (handle == null) return@let
                        val originalState = construction.state
                        dragCallback = callback@{ pos ->
                            val transformation = LorentzMatrix.translation(dragStartLocation, pos)
                            construction.applyTransform(handle, originalState, transformation)
                        }
                    }

                    Tool.Point -> {
                        val pt = viewport.pxToHyperbolic(click) ?: return@let
                        construction.freePoint(pt)
                    }
                    Tool.Geodesic -> {
                        val nearby = pointNear(click) ?: return@let
                        construction.select(nearby)
                        if (construction.selectedPoints.size == 2) {
                            val (a, b) = construction.selectedPoints.toList()
                            construction.add("geo", Expressions.geodesicThroughPoints(a,b))
                            construction.deselectAll()
                        }
                    }

                    Tool.Triangle -> {
                        val nearby = pointNear(click) ?: return@let
                        construction.select(nearby)
                        println(construction.selectedPoints)
                        if (construction.selectedPoints.size == 3) {
                            val (a, b, c) = construction.selectedPoints.toList()
                            construction.add("triangle", Expressions.triangleFromPoints(a,b, c))
                            construction.deselectAll()
                        }
                    }

                    Tool.Transform -> {
                        // TODO Create copy when selecting triangle
                        var triangle: Var<Primitive.Triangle>? = null
                        construction.forEach<Primitive.Triangle> { h, name, constructed ->
                            triangle = h
                        }
                        triangle ?: return@let
//                        construction.add("ccw", Expression.TriangleTransform(triangle, 0f, 0f, 0f))
                    }

                    Tool.CircleThroughPoints -> {
                        val nearby = pointNear(click) ?: return@let
                        construction.select(nearby)
                        println(construction.selectedPoints)
                        if (construction.selectedPoints.size == 2) {
                            val (a, b) = construction.selectedPoints.toList()
                            construction.add("circle", Expressions.circleThroughPoints(a,b))
                            construction.deselectAll()
                        }
                    }
                }
            }
            val input = engine.inputState
            dragCallback?.let {
                val currPos = viewport.pxToHyperbolic(Vec2<Px>(input.cursorPos)) ?: return@let
                it(currPos)
                if (!input.isLeftClick) dragCallback = null
            }
            // Everything done during one press (placing a point and dragging it, scrubbing a dragFloat, ...)
            // becomes a single undo step once the mouse is released
            if (!engine.inputState.isLeftClick) construction.commit()

            constructionRenderer.hypUniforms.edit {
                projection = when (viewport.projection) {
                    Projection.PoincareDisk -> ProjectionType.PoincareDisk
                    Projection.UpperHalfPlane -> ProjectionType.UpperHalfPlane
                    Projection.Hyperboloid -> ProjectionType.Hyperboloid
                }.id
            }
            // Projection may have been toggled by the GUI this frame
            viewport.update(windowSize)
            cameraUniforms.edit {
                modelViewProjectionMatrix.write(viewport.viewProjectionMatrix)
                invViewProjMat.write(viewport.viewProjectionInverse)
                viewport(windowSize.x.toFloat(), windowSize.y.toFloat())
            }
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
        onScroll {
            viewport.zoom(-cursorScroll.y)
        }
        onCursorMove {
            if (gui.wantsMouse) return@onCursorMove

//            if (released) selectedIndex = -1
            if (isRightClick) {
                viewport.rotate3D(cursorDelta)
            }
            if (isLeftClick) {
                // TODO ensure inside poincare disk
//                val pos = viewport.pxToHyperbolic(cursorPos)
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


