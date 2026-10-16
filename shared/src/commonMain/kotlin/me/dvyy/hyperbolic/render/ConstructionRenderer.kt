package me.dvyy.hyperbolic.render

import korlibs.math.geom.Vector2F
import me.dvyy.engine.buffers.UniformBuffer
import me.dvyy.engine.core.Geometry
import me.dvyy.engine.core.instance
import me.dvyy.engine.core.resources.GPUResourceManager
import me.dvyy.engine.core.resources.ResourceOwner
import me.dvyy.engine.core.resources.ResourceScope
import me.dvyy.engine.core.set
import me.dvyy.engine.structs.Vec3fStruct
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
    val triangleNormals = gpuResources.storageBuffer(Vec3fStruct, 128)
    val hypUniforms = gpuResources.uniformBuffer(HyperbolicUniforms)

    // expects a single color target output
    val hypMaterial = HyperbolicMaterial.instance {
        camera set cameraUniforms
        uniforms set hypUniforms
        vertices set hyperbolicQuads
        planes set triangleNormals
    }

    private var instanceCount = 0
    val geometry get() = Geometry.FromBuffers(6, instanceCount)

    fun updateConstructionBuffers() {
        val proj = viewport.projection
        var normalIndex = 0
        hyperbolicQuads.edit { buffer ->
            construction.primitives.forEachIndexed { index, primitive ->
                buffer[index] {
                    normalStart = normalIndex
                    normalCount = primitive.normalCount
                    color(Colors.primary)

                    when (primitive) {
                        is HyperbolicPoint -> {
                            val center = proj.project(primitive)
                            val topLeft = center.vec.minus(Vector2F(0.1f, 0.1f))
                            rect(topLeft.x, topLeft.y, 0.2f, 0.2f)
                        }

                        is Primitive.Triangle -> {
                            val bounds = proj.getBoundingRect(primitive.a, primitive.b, primitive.c)
                            val pad = 2f * viewport.unitsPerPx   // room for the AA fringe outside the edge
                            rect(bounds.min.x - pad, bounds.min.y - pad, bounds.width + 2 * pad, bounds.height + 2 * pad)
                        }

                        is Primitive.Geodesic -> TODO()
                    }
                    primitive.applyNormals(normalIndex, triangleNormals)
                }
                // Normals are in a separate buffer, each primitive defines how many it needs, we increment them here indepenent from idnex
                normalIndex += primitive.normalCount
            }
            instanceCount = construction.primitives.size
        }
    }
}