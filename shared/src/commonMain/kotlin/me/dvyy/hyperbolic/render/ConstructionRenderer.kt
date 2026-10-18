package me.dvyy.hyperbolic.render

import korlibs.math.geom.Vector2F
import me.dvyy.engine.buffers.UniformBuffer
import me.dvyy.engine.core.Geometry
import me.dvyy.engine.core.instance
import me.dvyy.engine.core.resources.GPUResourceManager
import me.dvyy.engine.core.resources.ResourceOwner
import me.dvyy.engine.core.resources.ResourceScope
import me.dvyy.engine.core.set
import me.dvyy.engine.structs.invoke
import me.dvyy.engine.ui.Colors
import me.dvyy.hyperbolic.editor.Viewport
import me.dvyy.hyperbolic.model.construction.Construction
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.Primitive
import me.dvyy.hyperbolic.render.structs.*

class ConstructionRenderer(
    private val cameraUniforms: UniformBuffer<CameraUniforms>,
    private val construction: Construction,
    private val viewport: Viewport,
    private val gpuResources: GPUResourceManager,
    override val resources: ResourceOwner,
) : ResourceScope {
    val hyperbolicQuads = gpuResources.storageBuffer(HypQuad, 128)
    val primitiveData = gpuResources.byteAddressBuffer(4096)
    val hypUniforms = gpuResources.uniformBuffer(HyperbolicUniforms)

    // expects a single color target output
    val hypMaterial = HyperbolicMaterial.instance {
        camera set cameraUniforms
        uniforms set hypUniforms
        vertices set hyperbolicQuads
        data set primitiveData
    }

    private var instanceCount = 0
    val geometry get() = Geometry.FromBuffers(6, instanceCount)

    fun updateConstructionBuffers() {
        val proj = viewport.projection
        primitiveData.clear()
        hyperbolicQuads.edit { buffer ->
            construction.primitives.forEachIndexed { index, primitive ->
                buffer[index] {
                    color(Colors.primary)

                    when (primitive) {
                        is HyperbolicPoint -> {
                            type = ElementType.Point
                            dataOffset = 0
                            val center = proj.project(primitive)
                            val topLeft = center.vec.minus(Vector2F(0.1f, 0.1f))
                            rect(topLeft.x, topLeft.y, 0.2f, 0.2f)
                        }

                        is Primitive.Triangle -> {
                            type = ElementType.Triangle
                            // Only touch the triangle's own refs in here, the context segment is primitiveData's, not the quad buffer's
                            dataOffset = primitiveData.append(HypTriangle) {
                                val (e0, e1, e2) = primitive.edgeNormals()
                                n0(e0)
                                n1(e1)
                                n2(e2)
                            }.offset
                            val bounds = proj.getBoundingRect(primitive.a, primitive.b, primitive.c)
                            val pad = 2f * viewport.unitsPerPx   // room for the AA fringe outside the edge
                            rect(bounds.min.x - pad, bounds.min.y - pad, bounds.width + 2 * pad, bounds.height + 2 * pad)
                        }

                        is Primitive.Geodesic -> TODO()
                    }
                }
            }
            instanceCount = construction.primitives.size
        }
    }
}
