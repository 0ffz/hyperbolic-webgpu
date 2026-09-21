package me.dvyy.engine.core

/**
 * Specifies how vertex and index data should be attached to a shader on the GPU.
 */
sealed interface Geometry {
    /** Shader procedurally reads vertices/indices from buffers on the GPU. */
    data class FromBuffers(val vertices: Int, val instances: Int = 1) : Geometry
}

class Mesh(
    val geometry: Geometry
) {
}