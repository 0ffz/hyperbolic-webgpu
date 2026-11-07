package me.dvyy.engine.ui

import io.ygdrasil.webgpu.Color
import me.dvyy.engine.core.text.Font
import kotlin.math.abs
import kotlin.math.max

/**
 * How a run of glyphs is drawn. Anything left null comes from where the text is drawn (the widget's font and color).
 * Create these once and reuse them, rather than per frame.
 *
 * @param scale font size relative to the base size.
 * @param baselineShift how far up to move glyphs, in multiples of the base size (negative moves them down).
 */
class TextStyle(
    val color: Color? = null,
    val font: Font? = null,
    val scale: Float = 1f,
    val baselineShift: Float = 0f,
) {
    companion object {
        val Default = TextStyle()
    }
}

/**
 * What a [TextFormatter] uses to turn source text into glyphs, left to right. Every glyph comes from a range of the
 * source, which is how a text field knows where its caret can go: between source characters that were drawn as-is,
 * and at the ends of [replace]d ranges. Source characters a formatter skips get no caret stops.
 */
interface TextLayoutBuilder {
    /** Text being formatted. */
    val source: String

    /** Draws the source characters from [start] until [end] as they are. */
    fun text(start: Int, end: Int, style: TextStyle = TextStyle.Default)

    /** Draws [display] in place of the source from [start] until [end], e.g. "pi" as "π". The caret skips over it. */
    fun replace(start: Int, end: Int, display: String, style: TextStyle = TextStyle.Default)

    /** Moves the pen by [em] times the base size without drawing anything, e.g. to space out operators. */
    fun space(em: Float)

    /** Underlines the source from [start] until [end] (once laid out), e.g. to mark a parse error. */
    fun underline(start: Int, end: Int, color: Color)
}

/**
 * Turns source text into glyphs by calling [TextLayoutBuilder] functions, e.g. by walking tokens from a lexer.
 * Runs every frame for every field it's used on, so cache anything expensive on the source string.
 */
fun interface TextFormatter {
    fun TextLayoutBuilder.format(text: String)
}

/** Draws text as-is. */
object PlainText : TextFormatter {
    override fun TextLayoutBuilder.format(text: String) = this.text(0, text.length)
}

/**
 * One line of formatted glyphs, which widgets measure, draw and hit-test. Filled by running a [TextFormatter] in
 * [layout], and reused between calls (struct-of-arrays like [Layout]), so laying out text doesn't allocate once
 * the arrays have grown.
 *
 * Positions are relative to the pen's start, x to the right and y up from the baseline.
 */
class TextLayout : TextLayoutBuilder {
    override var source = ""
        private set

    /** Font and size that [TextStyle]s are relative to. */
    private lateinit var baseFont: Font
    private var baseSize = 0f
    private var pen = 0f

    var glyphCount = 0
        private set
    private var capacity = 64
    private var chars = CharArray(capacity)
    private var glyphX = FloatArray(capacity)
    private var glyphShift = FloatArray(capacity)
    private var glyphSize = FloatArray(capacity)
    private var glyphStyle = arrayOfNulls<TextStyle>(capacity)

    /** Pen x at each source index (source length + 1 of them), NaN where the caret can't go. */
    var caretX = FloatArray(capacity + 1)
        private set

    private var underlineCount = 0
    private var underlines = IntArray(8)
    private var underlineColors = arrayOfNulls<Color>(4)

    /** Total advance of the line. */
    var width = 0f
        private set

    /** Furthest any glyph's line box reaches above / below the baseline, so the height is [ascent] + [descent]. */
    var ascent = 0f
        private set
    var descent = 0f
        private set

    val height get() = ascent + descent

    /** Lays out [text] by running [formatter] on it, measuring styles relative to [font] at [size]. */
    fun layout(text: String, formatter: TextFormatter, font: Font, size: Float): TextLayout {
        source = text
        baseFont = font
        baseSize = size
        pen = 0f
        glyphCount = 0
        underlineCount = 0
        if (caretX.size < text.length + 1) caretX = FloatArray(text.length + 1)
        caretX.fill(Float.NaN, 0, text.length + 1)
        ascent = font.metrics.ascender.toFloat() * size
        descent = -font.metrics.descender.toFloat() * size
        with(formatter) { format(text) }
        // The caret can always go at the start and end
        if (caretX[0].isNaN()) caretX[0] = 0f
        if (caretX[text.length].isNaN()) caretX[text.length] = pen
        width = pen
        return this
    }

    override fun text(start: Int, end: Int, style: TextStyle) {
        for (i in start until end) {
            caretX[i] = pen
            emit(source[i], style)
        }
        caretX[end] = pen
    }

    override fun replace(start: Int, end: Int, display: String, style: TextStyle) {
        caretX[start] = pen
        for (i in start + 1 until end) caretX[i] = Float.NaN
        for (char in display) emit(char, style)
        caretX[end] = pen
    }

    override fun space(em: Float) {
        pen += em * baseSize
    }

    override fun underline(start: Int, end: Int, color: Color) {
        if (underlineCount * 2 == underlines.size) {
            underlines = underlines.copyOf(underlines.size * 2)
            underlineColors = underlineColors.copyOf(underlineColors.size * 2)
        }
        underlines[underlineCount * 2] = start
        underlines[underlineCount * 2 + 1] = end
        underlineColors[underlineCount] = color
        underlineCount++
    }

    private fun emit(char: Char, style: TextStyle) {
        if (glyphCount == capacity) grow()
        val font = style.font ?: baseFont
        val size = baseSize * style.scale
        val shift = style.baselineShift * baseSize
        val i = glyphCount++
        chars[i] = char
        glyphX[i] = pen
        glyphShift[i] = shift
        glyphSize[i] = size
        glyphStyle[i] = style
        ascent = max(ascent, font.metrics.ascender.toFloat() * size + shift)
        descent = max(descent, -font.metrics.descender.toFloat() * size - shift)
        pen += (font.glyph(char)?.advance?.toFloat() ?: 0f) * size
    }

    /** Source index of the caret stop closest to [x]. */
    fun indexAt(x: Float): Int {
        var best = 0
        var bestDistance = Float.MAX_VALUE
        for (i in 0..source.length) {
            val stop = caretX[i]
            if (stop.isNaN()) continue
            val distance = abs(stop - x)
            if (distance < bestDistance) {
                best = i
                bestDistance = distance
            }
        }
        return best
    }

    /** Next caret stop after [index] in [direction] (1 or -1), or [index] itself at either end. */
    fun nextStop(index: Int, direction: Int): Int {
        var i = index + direction
        while (i in 0..source.length) {
            if (!caretX[i].isNaN()) return i
            i += direction
        }
        return index
    }

    /** Draws the glyphs with their baseline starting at ([x], [baseline]) on [canvas], in [color] unless styled. */
    fun draw(canvas: Canvas, x: Float, baseline: Float, color: Color) {
        for (i in 0 until glyphCount) {
            val style = glyphStyle[i]!!
            canvas.glyph(
                x + glyphX[i], baseline - glyphShift[i], chars[i],
                style.font ?: baseFont, glyphSize[i], style.color ?: color,
            )
        }
        val metrics = baseFont.metrics
        for (u in 0 until underlineCount) {
            val from = caretX[underlines[u * 2]]
            val to = caretX[underlines[u * 2 + 1]]
            if (from.isNaN() || to.isNaN()) continue
            canvas.rect(
                x + from, baseline - metrics.underlineY.toFloat() * baseSize,
                to - from, max(1f, metrics.underlineThickness.toFloat() * baseSize),
                underlineColors[u]!!, radius = 0f,
            )
        }
    }

    private fun grow() {
        capacity *= 2
        chars = chars.copyOf(capacity)
        glyphX = glyphX.copyOf(capacity)
        glyphShift = glyphShift.copyOf(capacity)
        glyphSize = glyphSize.copyOf(capacity)
        glyphStyle = glyphStyle.copyOf(capacity)
    }
}
