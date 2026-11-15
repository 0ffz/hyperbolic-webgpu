package me.dvyy.hyperbolic

import me.dvyy.engine.Time
import me.dvyy.engine.core.Scene
import me.dvyy.engine.structs.invoke
import me.dvyy.engine.structs.write
import me.dvyy.engine.ui.Colors
import me.dvyy.engine.ui.Tailwind
import me.dvyy.engine.ui.UiRenderer
import me.dvyy.engine.ui.UiResources
import me.dvyy.engine.ui.layout.*
import me.dvyy.generated.shaders.*
import me.dvyy.hyperbolic.editor.Viewport
import me.dvyy.hyperbolic.model.construction.Construction
import me.dvyy.hyperbolic.model.construction.Expressions
import me.dvyy.hyperbolic.model.construction.Expressions.invoke
import me.dvyy.hyperbolic.model.construction.Tools
import me.dvyy.hyperbolic.model.construction.lit
import me.dvyy.hyperbolic.model.geometry.Projection
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.render.ConstructionRenderer
import me.dvyy.hyperbolic.render.projection
import me.dvyy.hyperbolic.ui.constructionPanel
import kotlin.math.sin

fun Scene.hyperbolicGeometryScene() {
    val viewport = Viewport()
    val construction = Construction().apply {
        //TODO load from file/some default construction
        val circleCenter = freePoint(HyperbolicPoint(-1f, -1f))
        val circle = add("circle", Expressions.circleWithRadius(circleCenter, 1f.lit))
//        add("circle", Expressions.circleWithRadius(circleCenter, 2f.lit))
//        add("circle", Expressions.circleWithRadius(circleCenter, 3f.lit))
//        add("circle", Expressions.circleWithRadius(circleCenter, 4f.lit))
        val geoA = add("geodesic", Expressions.geodesicThroughPoints(freePoint(HyperbolicPoint(1f, 0f)), freePoint()))
        val geoB = add("geodesic", Expressions.geodesicThroughPoints(freePoint(HyperbolicPoint(1f, 1f)), freePoint()))
        add("intersection", Expressions.intersection(geoA, circle))
        val transform = add("transform", Expressions.transform(0f.lit, 0f.lit, 0f.lit))
        add("applyExpr", Expressions.applyTransform(transform, circle))
        add("applyExpr", Expressions.applyTransform(transform, circleCenter))
        clearHistory()
    }
    val cameraUniforms = gpuResources.uniformBuffer(Camera)
    val uiRenderer = UiRenderer(cameraUniforms, UiResources(gpuResources, resources))
    val constructionRenderer = ConstructionRenderer(cameraUniforms, construction, viewport, gpuResources, resources)
    constructionRenderer.setupHyperbolicRenderPass()
    uiRenderer.setupUiRenderPass()

//    val gui = TinyGUI(uiRenderer.buffers, inputState = engine.inputState)
    val tools = Tools(viewport, construction)
    val ui = GUI(engine.inputState, uiRenderer.buffers)
    onUpdate {
        viewport.update(windowSize)
        construction.build()
        constructionRenderer.updateConstructionBuffers()

        val t = Time.gameTime
        context(viewport) {
            ui.use(windowSize.x, windowSize.y) {
                // left sidebar
                surface(theme.surfaceContainer, width = 300.dp, height = Fill, cornerRadius = 0f, padding = 4) {
                    constructionPanel(construction, viewport)
                    return@surface
                    column(align = Align.CENTER, gap = 4) {
                        surface(Tailwind.red.s500, 100.dp, (100 + 100 * sin(t)).dp) {}
                        surface(Tailwind.green.s500) {
                            text("asdfgsfsd fsf sdfsd f")
                        }
                        surface(Tailwind.blue.s500, 100.dp, 100.dp) {}
                        row(gap = 8) {
                            button("asdf", colors = Colors.primaryButton, onClick = { println("Clicked!") }) {
                                text("Clicked n times")
                            }
                            button("asdf2", colors = Colors.primarySurfaceButton, onClick = { println("Clicked!") }) {
                                text("Another asdf")
                            }
                            button("asdf2", colors = Colors.primarySurfaceButton, onClick = { println("Clicked!") }) {
                                text("Another asdf")
                            }
                        }
                    }
                }
            }
//            gui.use(windowSize.x.toFloat(), windowSize.y.toFloat()) {
//                // Draw text labels for all points above hyperbolic canvas, but below the rest of the UI
//                withFont(fonts.math, 24f) {
//                    construction.forEach<Primitive> { handle, name, constructed ->
//                        when (constructed) {
//                            is HyperbolicPoint -> {
//                                val pos = viewport.projection.toWorld(constructed).ndc.px + Vec2(5f, 5f)
//                                drawText(pos, name)
//                            }
//
//                            else -> {}
//                        }
//                    }
//                }
//                // A row, so the sidebar is cut off the left and the tool bar centers in the space to its right
//                row(height = Rest, gap = 0f) {
//                    constructionPanel(construction, viewport)
//                    toolBar(tools.currentTool, onChangeTool = { tools.currentTool = it })
//                }
//            }

            if(ui.interactions.unhandledClick)
                tools.update(engine.inputState.leftPressPos)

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
        // The GUI reads clicks, scrolling and key presses from the input state itself
        onKeyPress { press ->
//            if (gui.wantsKeyboard) return@onKeyPress
            // undo/redo
            if (press.primary && press.key == "z") {
                if (press.shift) construction.redo() else construction.undo()
            }
        }
        onScroll {
//            if (gui.wantsMouse) return@onScroll
            viewport.zoom(-cursorScroll.y)
        }
        onCursorMove {
//            if (gui.wantsMouse) return@onCursorMove

            if (isRightClick) {
                viewport.rotate3D(cursorDelta)
            }
        }
    }
}


