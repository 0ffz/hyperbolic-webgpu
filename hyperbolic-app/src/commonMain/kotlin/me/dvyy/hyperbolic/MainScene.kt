package me.dvyy.hyperbolic

import me.dvyy.engine.core.Scene
import me.dvyy.engine.structs.invoke
import me.dvyy.hyperbolic.render.invoke
import me.dvyy.engine.structs.write
import me.dvyy.engine.ui.TinyGUI
import me.dvyy.engine.ui.UiRenderer
import me.dvyy.engine.ui.UiResources
import me.dvyy.generated.shaders.*
import me.dvyy.hyperbolic.editor.Viewport
import me.dvyy.hyperbolic.editor.ndc
import me.dvyy.hyperbolic.editor.px
import me.dvyy.hyperbolic.model.construction.Construction
import me.dvyy.hyperbolic.model.construction.Expressions
import me.dvyy.hyperbolic.model.construction.Expressions.invoke
import me.dvyy.hyperbolic.model.construction.Tools
import me.dvyy.hyperbolic.model.construction.lit
import me.dvyy.hyperbolic.model.geometry.Projection
import me.dvyy.engine.math.Vec2
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.Primitive
import me.dvyy.hyperbolic.render.ConstructionRenderer
import me.dvyy.hyperbolic.render.projection
import me.dvyy.hyperbolic.ui.constructionPanel
import me.dvyy.hyperbolic.ui.toolPanel
import me.dvyy.hyperbolic.ui.viewPanel

fun Scene.hyperbolicGeometryScene() {
    val viewport = Viewport()
    val construction = Construction().apply {
        //TODO load from file/some default construction
        val circleCenter = freePoint(HyperbolicPoint(-1f, -1f))
        val circle = add("circle", Expressions.circleWithRadius(circleCenter, 1f.lit))
        add("circle", Expressions.circleWithRadius(circleCenter, 2f.lit))
        add("circle", Expressions.circleWithRadius(circleCenter, 3f.lit))
        add("circle", Expressions.circleWithRadius(circleCenter, 4f.lit))
        val geoA = add("geodesic", Expressions.geodesicThroughPoints(freePoint(HyperbolicPoint(1f, 0f)), freePoint()))
        val geoB = add("geodesic", Expressions.geodesicThroughPoints(freePoint(HyperbolicPoint(1f, 1f)), freePoint()))
        add("intersection", Expressions.intersection(geoA, circle))
        val transform = add("transform", Expressions.transform(0f.lit))
        add("applyExpr", Expressions.applyTransform(transform, circle))
        add("applyExpr", Expressions.applyTransform(transform, circleCenter))
        clearHistory()
    }
    val cameraUniforms = gpuResources.uniformBuffer(Camera)
    val uiRenderer = UiRenderer(cameraUniforms, UiResources(gpuResources, resources))
    val constructionRenderer = ConstructionRenderer(cameraUniforms, construction, viewport, gpuResources, resources)
    constructionRenderer.setupHyperbolicRenderPass()
    uiRenderer.setupUiRenderPass()

    val gui = TinyGUI(uiRenderer.buffers, inputState = engine.inputState)
    val tools = Tools(gui, viewport, construction)

    onUpdate {
        viewport.update(windowSize)
        construction.build()
        constructionRenderer.updateConstructionBuffers()

        context(viewport) {
            gui.use(windowSize.x.toFloat(), windowSize.y.toFloat()) {
                // Draw text labels for all points above hyperbolic canvas, but below the rest of the UI
                withFont(fonts.math, 24f) {
                    construction.forEach<Primitive> { handle, name, constructed ->
                        when (constructed) {
                            is HyperbolicPoint -> {
                                val pos = viewport.projection.toWorld(constructed).ndc.px + Vec2(5f, 5f)
                                drawText(pos, name)
                            }

                            else -> {}
                        }
                    }
                }
                // Panels, stacked down the left of the screen until they're dragged out
                viewPanel(viewport)
                panel("Tools", width = 240f) {
                    toolPanel(tools.currentTool, onChangeTool = { tools.currentTool = it })
                }
                // Last, since it takes the rest of the height
                constructionPanel(construction)
            }

            tools.update()

            // When drag released, commit construction so users can undo. Don't commit every frame.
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
            gui.withKeyPress(press)
            if (gui.wantsKeyboard) return@onKeyPress
            // undo/redo
            if (press.primary && press.key == "z") {
                if (press.shift) construction.redo() else construction.undo()
            }
        }
        onCursorClick {
            if (isLeftClick) gui.withClick(cursorPos)
        }
        onScroll {
            gui.withScroll(cursorScroll.y.toFloat())
            if (gui.wantsMouse) return@onScroll
            viewport.zoom(-cursorScroll.y)
        }
        onCursorMove {
            if (gui.wantsMouse) return@onCursorMove

            if (isRightClick) {
                viewport.rotate3D(cursorDelta)
            }
        }
    }
}


