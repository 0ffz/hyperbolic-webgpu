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
import me.dvyy.engine.ui.theme.mix
import me.dvyy.generated.shaders.*
import me.dvyy.hyperbolic.model.construction.Construction
import me.dvyy.hyperbolic.model.construction.DisplayOptions
import me.dvyy.hyperbolic.model.geometry.Projection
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

    /** Screen-to-hyperbolic conversions shared by every shape's [calculateBoundingQuad] in a frame. */
    val screenSamples = ScreenSamples()

    /** When set, [calculateBoundingQuad] records each frame's search here for the debug overlay. */
    var boundsDebug: BoundsDebug? = null

    fun updateConstructionBuffers() {
        val proj = viewport.projection
        screenSamples.reset()
        boundsDebug?.reset()
        primitiveData.clear()
        hyperbolicQuads.clear()
        hyperbolicQuads.edit { buffer ->
            fun renderPrimitive(
                primitive: Primitive,
                options: DisplayOptions,
                name: String? = null,
            ) {
                if (options.color == Colors.transparent) return
                val selected = name != null && name in construction.selectedShapes
                val hovered = !selected && name != null && construction.isHovered(name)
                val colored = when {
                    selected -> options.color.mix(theme.primary, 0.7)
                    hovered -> options.color.mix(theme.primary, 0.3)
                    else -> options.color
                }
                when (primitive) {
                    is HyperbolicPoint -> {
                        val clip = viewport.viewProjectionMatrix * proj.toWorld(primitive).withW(1.0)
                        // Behind the camera the perspective divide flips the point to the opposite side of the screen
                        if (clip.w <= 0.0) return
                        // Points are drawn as an overlay without depth, so hide the ones the surface covers ourselves
                        if (viewport.isOccluded(primitive)) return
                        buffer.append {
                            type = ElementType.Point
                            dataOffset = 0

                            val center = viewport.ndcToPx(clip.perspectiveDivide().xy)
                            val size = Vec2<Px>(10f, 10f)
                            val topLeft = viewport.pxToNdc(center.minus(size))
                            val bottomRight = viewport.pxToNdc(center.plus(size))
                            val sizeNDC = bottomRight - topLeft
                            rect(topLeft.x, topLeft.y, sizeNDC.x, sizeNDC.y)
                            style {
                                fill(
                                    when {
                                        selected -> theme.primary
                                        hovered -> theme.surfaceContainer.mix(theme.primary, 0.3)
                                        else -> theme.surfaceContainer
                                    }
                                )
                                outline(if (selected) theme.primary else theme.onSurface)
                            }
                        }
                    }

                    is HyperbolicShape -> {
                        val bounds = context(viewport) { calculateBoundingQuad(primitive, screenSamples, boundsDebug) }
                        if (bounds == null) return
                        buffer.append {
                            val strokePx = if (proj == Projection.UpperHalfPlane) 12.0 else 6.0
                            val padded = bounds.inflate(viewport.pxToNdcSize(strokePx))
                            rect(padded.min.x, padded.min.y, padded.width, padded.height)
                            style {
                                fill(colored.copy(a = 0.1))
                                outline(colored)
                            }
                            when (primitive) {
                                is Circle -> {
                                    type = ElementType.Circle
                                    dataOffset = primitiveData.append(HypCircle) {
                                        center.position(primitive.center)
                                        radius = primitive.radius.toFloat()
                                    }.offset
                                }

                                is Geodesic -> {
                                    type = ElementType.Geodesic
                                    dataOffset = primitiveData.append(HypGeodesic) {
                                        normal(primitive.a geodesicNormal primitive.b)
                                    }.offset
                                }

                                is LineSegment -> {
                                    type = ElementType.LineSegment
                                    dataOffset = primitiveData.append(HypLineSegment) {
                                        a.position(primitive.a)
                                        b.position(primitive.b)
                                        normal(primitive.a geodesicNormal primitive.b)
                                    }.offset
                                }

                                is Triangle -> {
                                    type = ElementType.Triangle
                                    dataOffset = primitiveData.append(HypTriangle) {
                                        val (e0, e1, e2) = primitive.edgeNormals()
                                        n0(e0)
                                        n1(e1)
                                        n2(e2)
                                    }.offset
                                }
                            }
                        }
                    }

                    Primitive.Background -> {
                        buffer.append {
                            type = ElementType.Background
                            rect(-1f, -1f, 2f, 2f)
                            style {
                                fill(theme.surfaceContainerLow)
                                outline(if (theme == Themes.light) Color(0.1, 0.1, 0.1, 0.3) else theme.surfaceContainerHigh)
                            }
                        }
                    }

                    is Primitive.Isomorphism -> {}
                    is Primitive.Tiling -> {
                        buffer.append {
                            type = ElementType.Tiling
                            dataOffset = primitiveData.append(HypTiling) {
                                p = primitive.p.toFloat()
                                q = primitive.q.toFloat()
                                r = primitive.r.toFloat()
                            }.offset
                            rect(-1f, -1f, 2f, 2f)
                            style {
                                fill(colored.copy(a = 0.1))
                                outline(colored)
                            }
                        }

                    }
//                    is LorentzMatrix -> {
//                        val size = 3
//                        for(i in -size..size) {
//                            for(j in -size..size) {
//                                val pt = HyperbolicPoint(i.toDouble(), j.toDouble())
//                                val geo = Geodesic(pt, primitive * pt)
//
//                                renderPrimitive(LineSegment(pt, pt.boost(geo, 0.1)), options, null)
//                            }
//                        }
//                    }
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
