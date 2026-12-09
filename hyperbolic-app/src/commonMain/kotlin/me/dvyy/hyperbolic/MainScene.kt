package me.dvyy.hyperbolic

import me.dvyy.engine.Time
import me.dvyy.engine.core.Key
import me.dvyy.engine.core.Scene
import me.dvyy.engine.structs.invoke
import me.dvyy.engine.structs.write
import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.components.foundation.*
import me.dvyy.engine.ui.layout.Fill
import me.dvyy.engine.ui.layout.dp
import me.dvyy.engine.ui.render.UiRenderer
import me.dvyy.engine.ui.render.UiResources
import me.dvyy.generated.shaders.*
import me.dvyy.hyperbolic.model.construction.Construction
import me.dvyy.hyperbolic.model.construction.Tools
import me.dvyy.hyperbolic.model.geometry.Projection
import me.dvyy.hyperbolic.render.BoundsDebug
import me.dvyy.hyperbolic.render.ConstructionRenderer
import me.dvyy.hyperbolic.render.Viewport
import me.dvyy.hyperbolic.render.projection
import me.dvyy.hyperbolic.ui.boundsDebugOverlay
import me.dvyy.hyperbolic.ui.construction.constructionLabels
import me.dvyy.hyperbolic.ui.construction.constructionPanel
import me.dvyy.hyperbolic.ui.construction.topBar
import me.dvyy.hyperbolic.ui.tools.toolBar

fun Scene.hyperbolicGeometryScene() {
    val viewport = Viewport()
    val construction = Construction().apply {
        update {
            addCells(
                "A = (0, -1)",
                "B = (1, 0)",
                "l = line(A,B)",
//                "c = triangle((0, 0), (1, 1), (0, 1))",
//                "M = boost(1)",
//                "b = M(a)",
//                "l = line(a, b)",
//                "cir = circle(a, 1)",
//                "I1, I2 = intersect(l, cir)",
            )
        }
    }
    val cameraUniforms = gpuResources.uniformBuffer(Camera)
    val uiRenderer = UiRenderer(cameraUniforms, UiResources(gpuResources, resources))
    val ui = GUI(engine.inputState, uiRenderer.buffers)
    val constructionRenderer = ConstructionRenderer(ui, cameraUniforms, construction, viewport, gpuResources, resources)
    constructionRenderer.setupHyperbolicRenderPass()
    uiRenderer.setupUiRenderPass()

    val tools = Tools(viewport, construction)
    var drawnState = construction.state
    var dragOwner: DragOwner? = null
    onUpdate {
        // The font atlas loads on another thread without waking the engine, keep rendering until it's ready
        if (!ui.prepare()) engine.requestRedraw()
        viewport.update(windowSize)
        constructionRenderer.updateConstructionBuffers()

        val t = Time.gameTime
        context(viewport, construction) {
            ui.use(windowSize.width, windowSize.height) {
                constructionRenderer.boundsDebug?.let { boundsDebugOverlay(it, constructionRenderer.screenSamples) }
                constructionLabels(construction)
                column {
                    topBar(coroutineScope)
                    // Left sidebar
                    row {
                        surface(width = 400.dp, height = Fill, color = theme.surfaceContainer, cornerRadius = 0f) {
                            blockPointer()
                            constructionPanel(coroutineScope)
                        }
                        // Bottom toolbar
                        // TODO box layout to place this more nicely
                        spacer(width = 4.dp)
                        box(width = Fill, height = Fill, alignX = Align.Start, alignY = Align.Center) {
                            toolBar(tools.currentTool, onChangeTool = { tools.currentTool = it; construction.deselectAll() })
                        }
                    }
                }
//                box(Fill, Fill, alignX = Align.End, alignY = Align.End) {
//                    text("FPS: ${Time.fps.toStringDecimal(1)}")
//                }
            }

            val input = engine.inputState
            // Decide who handles a left drag once, when the button goes down, so it can't be stolen midway
            // (e.g. by the cursor passing over a point or a panel)
            input.leftPressPos?.let { press ->
                dragOwner = when {
                    !ui.interactions.unhandledClick -> DragOwner.Gui
                    tools.onPress(press) -> DragOwner.Tool
                    else -> DragOwner.Camera
                }
            }
            if (dragOwner == DragOwner.Camera || input.isRightClick) viewport.rotate3D(input.frameCursorDelta)
            if (!input.isLeftClick) dragOwner = null
            tools.update()
            if (!ui.interactions.wantsMouse) viewport.zoom(-input.frameScroll.y)

            // When drag released, commit construction so users can undo. Don't commit every frame.
            if (!engine.inputState.isLeftClick) construction.commit()

            constructionRenderer.hypUniforms.edit {
                projection = when (viewport.projection) {
                    Projection.PoincareDisk -> ProjectionType.PoincareDisk
                    Projection.UpperHalfPlane -> ProjectionType.UpperHalfPlane
                    Projection.Klein -> ProjectionType.Klein
                    Projection.Gans -> ProjectionType.Gans
                    Projection.Band -> ProjectionType.Band
                    Projection.Hyperboloid -> ProjectionType.Hyperboloid
                    Projection.Hemisphere -> ProjectionType.Hemisphere
                }.id
            }
            // Request redraw when construction state changes
            if (construction.state !== drawnState) {
                drawnState = construction.state
                engine.requestRedraw()
            }

            // Projection may have been toggled by the GUI this frame
            viewport.update(windowSize)
            cameraUniforms.edit {
                modelViewProjectionMatrix.write(viewport.viewProjectionMatrix)
                invViewProjMat.write(viewport.viewProjectionInverse)
                viewport(windowSize.width.toFloat(), windowSize.height.toFloat())
            }
        }
    }
    input {
        // The GUI reads clicks, scrolling and key presses from the input state itself
        onKeyPress { press ->
            if (ui.interactions.wantsKeyboard) return@onKeyPress
            // undo/redo
            if (press.modifiers.primary && press.key == Key.of('z')) {
                if (press.modifiers.shift) construction.redo() else construction.undo()
            }
            // Toggle the bounding quad search overlay
            if (press.modifiers.primary && press.key == Key.of('b')) {
                constructionRenderer.boundsDebug = if (constructionRenderer.boundsDebug == null) BoundsDebug() else null
                this@hyperbolicGeometryScene.engine.requestRedraw()
            }
            if (press.key == Key.Escape) {
                tools.cancel()
                construction.deselectAll()
            }
        }
    }
}

/** What handles the current left-button drag, decided when the button is pressed. */
private enum class DragOwner { Gui, Tool, Camera }
