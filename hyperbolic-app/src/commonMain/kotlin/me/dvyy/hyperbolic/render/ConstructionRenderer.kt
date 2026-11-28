package me.dvyy.hyperbolic.render

import io.ygdrasil.webgpu.Color
import me.dvyy.engine.buffers.UniformBuffer
import me.dvyy.engine.core.*
import me.dvyy.engine.core.resources.GPUResourceManager
import me.dvyy.engine.core.resources.ResourceOwner
import me.dvyy.engine.core.resources.ResourceScope
import me.dvyy.engine.math.Px
import me.dvyy.engine.math.Vec2
import me.dvyy.engine.structs.invoke
import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.theme.Colors
import me.dvyy.engine.ui.theme.Tailwind
import me.dvyy.engine.ui.theme.Themes
import me.dvyy.generated.shaders.*
import me.dvyy.hyperbolic.editor.Viewport
import me.dvyy.hyperbolic.model.construction.Construction
import me.dvyy.hyperbolic.model.construction.DisplayOptions
import me.dvyy.hyperbolic.model.primitive.*
import me.dvyy.hyperbolic.model.primitive.Circle
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint

class ConstructionRenderer(
    val gui: GUI,
    private val cameraUniforms: UniformBuffer<Camera>,
    private val construction: Construction,
    private val viewport: Viewport,
    private val gpuResources: GPUResourceManager,
    override val resources: ResourceOwner,
) : ResourceScope {
    val theme get() = gui.theme
    val hyperbolicQuads = gpuResources.storageBuffer(HypQuad, 4096)
    val primitiveData = gpuResources.byteAddressBuffer(4096)
    val hypUniforms = gpuResources.uniformBuffer(HyperbolicUniforms)

    // expects a single color target output
    val hypMaterial = HyperbolicMaterial.instance {
        camera set cameraUniforms
        uniforms set hypUniforms
        vertices set hyperbolicQuads
        data set primitiveData
    }

    val geometry get() = Geometry.FromBuffers(6, hyperbolicQuads.size)

    fun updateConstructionBuffers() {
        val proj = viewport.projection
        primitiveData.clear()
        hyperbolicQuads.clear()
        hyperbolicQuads.edit { buffer ->
            fun renderPrimitive(
                primitive: Primitive,
                options: DisplayOptions,
                name: String? = null,
            ) {
                if(options.color == Colors.transparent) return
                val selected = name != null && name in construction.selectedShapes
                buffer.append {
                    when (primitive) {
                        is HyperbolicPoint -> {
                            type = ElementType.Point
                            dataOffset = 0
                            //TODO figure this out for hyperboloid model since it doesn't lay at z=0
                            val center = viewport.ndcToPx(viewport.worldSpaceToNDC(proj.toWorld(primitive)))
                            val size = Vec2<Px>(10f, 10f)
                            val topLeft = viewport.pxToNdc(center.minus(size))
                            val bottomRight = viewport.pxToNdc(center.plus(size))
                            val sizeNDC = bottomRight - topLeft
                            rect(topLeft.x, topLeft.y, sizeNDC.x, sizeNDC.y)
                            style {
                                fill(if (selected) theme.primary else theme.surfaceContainer)
                                outline(if (selected) theme.primary else theme.onSurface)
                            }
                        }

                        is Triangle -> {
                            type = ElementType.Triangle
                            // Only touch the triangle's own refs in here, the context segment is primitiveData's, not the quad buffer's
                            dataOffset = primitiveData.append(HypTriangle) {
                                val (e0, e1, e2) = primitive.edgeNormals()
                                n0(e0)
                                n1(e1)
                                n2(e2)
                            }.offset
                            val bounds = proj.boundTriangle(primitive.a, primitive.b, primitive.c, viewport::worldSpaceToNDC)
                            val strokePx = 6.0
                            // room for the AA fringe outside the edge
                            val padded = bounds.inflate(viewport.pxToNdcSize(strokePx))
                            rect(padded.min.x, padded.min.y, padded.width, padded.height)
                            style {
//                                fill(theme.primaryContainer.copy(a = 0.1))
//                                outline(theme.primaryContainer)
                                fill((if (selected) theme.primary else options.color).copy(a=0.1))
                                outline(if (selected) theme.primary else options.color)
                            }
                        }

                        is Geodesic -> {
                            type = ElementType.Geodesic
                            dataOffset = primitiveData.append(HypGeodesic) {
                                normal(primitive.a geodesicNormal primitive.b)
                            }.offset
                            rect(-1f, -1f, 2f, 2f) //TODO calculate bounds
                            style {
                                fill((if (selected) theme.primary else options.color).copy(a=0.1))
                                outline(if (selected) theme.primary else options.color)
                            }
                        }

                        Primitive.Background -> {
                            type = ElementType.Background
                            rect(-1f, -1f, 2f, 2f)
                            style {
                                fill(theme.surfaceContainerLow)
                                outline(if (theme == Themes.light) Color(0.1, 0.1, 0.1, 0.3) else theme.surfaceContainerHigh)
                            }
                        }

                        is Circle -> {
                            type = ElementType.Circle
                            dataOffset = primitiveData.append(HypCircle) {
                                center.position(primitive.center)
                                radius = primitive.radius.toFloat()
                            }.offset
                            rect(-1f, -1f, 2f, 2f) //TODO bound
                            style {
                                fill((if (selected) theme.primary else options.color).copy(a=0.1))
                                outline(if (selected) theme.primary else options.color)
                            }
                        }

                        is Primitive.Isomorphism -> {
                            // TODO this will incorrectly render old shapes
                            rect(-1f, -1f, 0f, 0f)
                        }
                    }
                }
            }
            renderPrimitive(Primitive.Background, DisplayOptions(Tailwind.black), null)
            // Render non hyperbolic points
            construction.forEach<Primitive> { (name, primitive, opts) ->
                if (primitive is HyperbolicPoint) return@forEach
                renderPrimitive(primitive, opts, name)
            }
            // Render hyperbolic points as overlay
            construction.forEach<HyperbolicPoint> { (name, primitive, opts) ->
                renderPrimitive(primitive, opts, name)
            }
        }
    }

    context(scene: Scene)
    fun setupHyperbolicRenderPass() {
        val depthTarget = scene.graph.depthTarget
        val colorTarget = scene.graph.swapchainTarget
        scene.graph.renderPass("Hyperbolic geometry") {
            write(colorTarget, LoadOp.Clear(theme.surfaceDim))
            writeDepth(depthTarget)
            uses(hypMaterial)
            execute { cmd -> // RenderPassDescriptor is created for us based on targets
                context(gpuResources) {
                    hyperbolicQuads.upload() //TODO this should be done automatically by render graph or something else?
                    primitiveData.upload()
                    cameraUniforms.upload()
                    hypUniforms.upload()
                }
                val hypGeometry = geometry
                cmd.draw(hypMaterial, hypGeometry)
            }
        }
    }
}
