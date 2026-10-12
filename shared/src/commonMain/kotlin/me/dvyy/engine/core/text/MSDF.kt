package me.dvyy.engine.core.text

import kotlinx.serialization.Serializable

/** Layout of an MSDF atlas generated with msdf-atlas-gen, with one [Variant] per font packed into it. */
@Serializable
data class MSDFAtlas(
    val atlas: Atlas,
    val variants: List<Variant>,
) {
    fun font(name: String): Font {
        val variant = variants.firstOrNull { it.name == name }
            ?: error("No font '$name' in atlas, available: ${variants.map { it.name }}")
        return Font(name, atlas, variant.metrics, variant.glyphs.associateBy { it.unicode })
    }

    @Serializable
    data class Variant(
        val name: String,
        val metrics: Metrics,
        val glyphs: List<Glyph>,
    )

    @Serializable
    data class Atlas(
        val type: String,
        val distanceRange: Double,
        val size: Double,
        val width: Int,
        val height: Int,
        val yOrigin: String,
    )

    @Serializable
    data class Metrics(
        val emSize: Double,
        val lineHeight: Double,
        val ascender: Double,
        val descender: Double,
        val underlineY: Double,
        val underlineThickness: Double,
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