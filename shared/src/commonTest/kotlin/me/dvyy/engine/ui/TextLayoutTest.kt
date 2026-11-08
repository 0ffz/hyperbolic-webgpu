package me.dvyy.engine.ui

import me.dvyy.engine.core.text.Font
import me.dvyy.engine.core.text.MSDFAtlas
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TextLayoutTest {
    /** Monospace font where every glyph is 0.5 em wide, so at size 10 each character is 5 px. */
    private val font = Font(
        "test",
        MSDFAtlas.Atlas("msdf", 4.0, 32.0, 256, 256, "bottom"),
        MSDFAtlas.Metrics(emSize = 1.0, lineHeight = 1.2, ascender = 0.9, descender = -0.3, underlineY = -0.1, underlineThickness = 0.05),
        (32..127).associateWith { MSDFAtlas.Glyph(it, advance = 0.5) },
    )
    private val layout = TextLayout()

    private val replacePi = TextFormatter { text ->
        val pi = text.indexOf("pi")
        if (pi < 0) this.text(0, text.length) else {
            this.text(0, pi)
            replace(pi, pi + 2, "P")
            this.text(pi + 2, text.length)
        }
    }

    @Test
    fun plainTextHasStopsBetweenEveryCharacter() {
        layout.layout("abc", PlainText, font, 10f)
        assertEquals(15f, layout.width)
        assertEquals(listOf(0f, 5f, 10f, 15f), layout.caretX.take(4))
        assertEquals(12f, layout.height)
        assertEquals(2, layout.indexAt(9f))
    }

    @Test
    fun replacedRangesOnlyHaveStopsAtTheirEnds() {
        layout.layout("apib", replacePi, font, 10f)
        // "aPb": the 2 source characters of "pi" take one glyph
        assertEquals(15f, layout.width)
        assertTrue(layout.caretX[2].isNaN())
        assertEquals(3, layout.nextStop(1, 1))
        assertEquals(1, layout.nextStop(3, -1))
        assertEquals(3, layout.indexAt(9f))
    }

    @Test
    fun scaledAndShiftedGlyphsGrowTheLine() {
        val big = TextStyle(scale = 2f, baselineShift = 0.5f)
        layout.layout("ab", { this.text(0, 1); this.text(1, 2, big) }, font, 10f)
        assertEquals(5f + 10f, layout.width)
        // 0.9 em ascender at 20 px, moved up 5 px
        assertEquals(18f + 5f, layout.ascent)
        assertEquals(3f, layout.descent)
    }
}
