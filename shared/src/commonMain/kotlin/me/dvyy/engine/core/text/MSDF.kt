package me.dvyy.engine.core.text

import kotlinx.serialization.Serializable

@Serializable
data class MSDFAtlas(
    val atlas: Atlas,
    val glyphs: List<Glyph>,
) {
    @Serializable
    data class Atlas(
        val type: String,
        val distanceRange: Int,
        val size: Int,
        val width: Int,
        val height: Int,
        val yOrigin: String,
    )

    @Serializable
    data class Glyph(
        val unicode: Int,
        val advance: Double,
        val planeBounds: Bounds? = null,
        val atlasBounds: Bounds? = null,
    )

    @Serializable
    data class Bounds(
        val left: Double,
        val bottom: Double,
        val right: Double,
        val top: Double,
    ) {
        val width: Double get() = right - left
        val height: Double get() = top - bottom
    }
}