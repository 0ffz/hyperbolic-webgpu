package me.dvyy.engine.ui.text

/** One font out of a combined [MSDFAtlas], with glyphs looked up by codepoint. */
class Font(
    val name: String,
    val atlas: MSDFAtlas.Atlas,
    val metrics: MSDFAtlas.Metrics,
    private val glyphs: Map<Int, MSDFAtlas.Glyph>,
) {
    fun glyph(char: Char) = glyphs[char.code] ?: glyphs['?'.code]

    /** Width of the characters of [text] from [start] until [end] at [size], without making a substring. */
    fun textWidth(text: String, size: Float, start: Int = 0, end: Int = text.length): Float {
        var width = 0.0
        for (i in start until end) width += glyph(text[i])?.advance ?: 0.0
        return width.toFloat() * size
    }

    fun lineHeight(size: Float) = metrics.lineHeight.toFloat() * size

    /**
     * Returns a copy of this font that falls back to [other]'s glyphs for codepoints it doesn't have,
     * like ImGui's MergeMode. Used to inline icon fonts, whose glyphs sit in the private use area.
     *
     * Merged glyphs are scaled by [scale] and moved so they're vertically centered on this font's line.
     */
    fun merge(other: Font, scale: Double = 1.0): Font {
        val dy = (metrics.ascender + metrics.descender) / 2 - (other.metrics.ascender + other.metrics.descender) / 2 * scale
        val merged = other.glyphs.mapValues { (_, glyph) ->
            glyph.copy(
                advance = glyph.advance * scale,
                planeBounds = glyph.planeBounds?.run {
                    MSDFAtlas.Bounds(left * scale, bottom * scale + dy, right * scale, top * scale + dy)
                },
            )
        }
        return Font(name, atlas, metrics, merged + glyphs)
    }
}
