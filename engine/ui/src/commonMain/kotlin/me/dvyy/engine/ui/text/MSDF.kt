package me.dvyy.engine.ui.text

import androidx.collection.mutableIntObjectMapOf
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
        val map = mutableIntObjectMapOf<Glyph>()
        variant.glyphs.forEach { map[it.unicode] = it }
        return Font(name, atlas, variant.metrics, map)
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
        val distanceRange: Float,
        val size: Float,
        val width: Int,
        val height: Int,
        val yOrigin: String,
    )

    @Serializable
    data class Metrics(
        val emSize: Float,
        val lineHeight: Float,
        val ascender: Float,
        val descender: Float,
        val underlineY: Float,
        val underlineThickness: Float,
    )


    @Serializable
    data class Glyph(
        val unicode: Int,
        val advance: Float,
        val planeBounds: Bounds? = null,
        val atlasBounds: Bounds? = null,
    )

    @Serializable
    data class Bounds(
        val left: Float,
        val bottom: Float,
        val right: Float,
        val top: Float,
    ) {
        val width: Float get() = right - left
        val height: Float get() = top - bottom
    }
}