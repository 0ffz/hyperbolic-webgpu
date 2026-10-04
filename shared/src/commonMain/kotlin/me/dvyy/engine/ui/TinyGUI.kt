package me.dvyy.engine.ui

import io.ygdrasil.webgpu.Color
import korlibs.math.geom.Size2F
import korlibs.math.geom.Vector2F
import me.dvyy.engine.core.InputState
import me.dvyy.engine.core.text.MSDFAtlas
import me.dvyy.engine.structs.*
import kotlin.math.pow
import kotlin.math.round

enum class Direction {
    VERTICAL, HORIZONTAL
}

object Colors {
    val primary = Color("#2b7fff")
    val red = Color("#fb2c36")
    val primaryDark = Color("#155dfc")
    val primaryHover = Color("#51a2ff")
    val background = Color("#27272a")
    val backgroundBorder = Color("#404040")
    fun srgbToLinear(c: Double): Double =
        if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)

    fun Color(hex: String): Color {
        val clean = hex.removePrefix("#").trim()
        val value = clean.toLong(16)

        return when (clean.length) {
            // RRGGBB
            6 -> {
                val r = srgbToLinear(((value shr 16) and 0xFF) / 255.0)
                val g = srgbToLinear(((value shr 8) and 0xFF) / 255.0)
                val b = srgbToLinear((value and 0xFF) / 255.0)
                Color(r, g, b, 1.0)
            }
            // AARRGGBB
            8 -> {
                val a = ((value shr 24) and 0xFF) / 255.0
                val r = srgbToLinear(((value shr 16) and 0xFF) / 255.0)
                val g = srgbToLinear(((value shr 8) and 0xFF) / 255.0)
                val b = srgbToLinear((value and 0xFF) / 255.0)
                Color(r, g, b, a)
            }
            // RGB shorthand (e.g. #FFF)
            3 -> {
                val r = srgbToLinear((((value shr 8) and 0xF) * 17) / 255.0)
                val g = srgbToLinear((((value shr 4) and 0xF) * 17) / 255.0)
                val b = srgbToLinear(((value and 0xF) * 17) / 255.0)
                Color(r, g, b, 1.0)
            }

            else -> throw IllegalArgumentException("Invalid hex color length: $hex")
        }
    }
}

class TinyGUI(val res: UiResources, val inputState: InputState) {
    var cursor = Vector2F()
    var direction = Direction.VERTICAL

    var quadIndex = 0
    var clickPos: Vector2F? = null
    val clickData = inputState

    fun reset() {
        cursor = Vector2F()
        direction = Direction.VERTICAL
        quadIndex = 0
        clickPos = null
    }

    fun appendCursor(size: Vector2F) {
        cursor = if (direction == Direction.VERTICAL) cursor.copy(y = cursor.y + size.y)
        else cursor.copy(x = cursor.x + size.x)
    }

    inline fun panel(name: String, block: () -> Unit) {
        val prevCursor = cursor
        val width = 220f
        rect(Colors.background, Vector2F(width, 140f), borderColor = Colors.backgroundBorder, borderWidth = 1f)
        cursor = prevCursor
        val headerSize = calcTextSize(name).y + 2f
        rect(Colors.backgroundBorder, Vector2F(width, headerSize))
        cursor = prevCursor + Vector2F(4f, 4f)
        text(name)
        block()
        cursor = prevCursor
    }

    fun withClick(position: Vector2F) {
        clickPos = position
    }

    val fontSize = 20
    private var atlas: MSDFAtlas? = null
    private var glyphMap: Map<Int, MSDFAtlas.Glyph> = emptyMap()

    /** Returns false while the font atlas is still loading, in which case nothing should be drawn. */
    fun prepare(): Boolean {
        val loaded = res.atlas.getOrNull() ?: return false
        if (loaded !== atlas) {
            atlas = loaded
            glyphMap = loaded.glyphs.associateBy { it.unicode }
        }
        return true
    }

    fun calcTextSize(text: String): Vector2F {
        val atlas = atlas ?: return Vector2F()
        val text = text.map { char -> atlas.glyphs.first { it.unicode == char.code } }
        val height = atlas.metrics.lineHeight.toFloat() * fontSize
        val totalWidth = text.sumOf { it.advance }.toFloat() * fontSize
        return Vector2F(totalWidth, height)
    }

    fun text(text: String) {
        val atlas = atlas ?: return
        var xOffset = cursor.x
        var totalWidth = 0f
        val ascender = (atlas.metrics.ascender * fontSize).toFloat()
        val height = atlas.metrics.lineHeight.toFloat() * fontSize
        val baseline = round(cursor.y + ascender)
        res.primitiveQuadData.edit {
            for (char in text) {
                val glyph = glyphMap[char.code] ?: glyphMap['?'.code] ?: continue
                val advance = glyph.advance.toFloat() * fontSize
                xOffset += advance
                val bounds = glyph.planeBounds ?: continue
                val width = bounds.width.toFloat() * fontSize
                val height = bounds.height.toFloat() * fontSize
                totalWidth += advance
                it[quadIndex] {
                    rect {
                        //TODO correctly skip adding triangles for whitespace but advance
                        x = xOffset - advance + bounds.left.toFloat() * fontSize
                        y = baseline - bounds.top.toFloat() * fontSize; z = width; w = height
                    }
                    color { x = 1f; y = 1f; z = 1f; w = 1f }
                    atlasBounds {
                        val atlasBounds = glyph.atlasBounds ?: return@atlasBounds
                        val width = atlas.atlas.width.toFloat()
                        val height = atlas.atlas.height.toFloat()
                        x = atlasBounds.left.toFloat() / width
                        y = 1f - atlasBounds.top.toFloat() / height
                        z = atlasBounds.width.toFloat() / width
                        w = atlasBounds.height.toFloat() / height
                    }
                    borderWidth = 0f
                    borderColor.w = 0f
                }
                quadIndex++
            }
        }
        val size = Vector2F(totalWidth, height)
        appendCursor(size)
    }

    fun slider(value: Double, min: Double = 0.0, max: Double = 1.0) {
        val prev = cursor
        rect(Colors.backgroundBorder, Vector2F(100, 50))
        val after = cursor
        cursor = prev
        appendCursor(Vector2F(((value - min) / max), 0.0))
        rect(Colors.primary, Vector2F(25, 50))
        cursor = after
    }

    fun isInBounds(position: Vector2F?, cursor: Vector2F, size: Vector2F): Boolean {
        return position != null && position.x in cursor.x..(cursor.x + size.x) && position.y in cursor.y..(cursor.y + size.y)
    }

    operator fun Size2F.plus(other: Size2F): Size2F {
        return Size2F(width + other.width, height + other.height)
    }

    inline fun button(text: String, onClick: () -> Unit) {
        val prevCursor = cursor
        val padding = Vector2F(4f, 4f)
        val size = calcTextSize(text) + padding + padding
        if (isInBounds(clickPos, cursor, size)) {
            onClick()
            clickPos = null
        }
        val hovered = isInBounds(inputState.cursorPos, cursor, size)
        val color = if (hovered) Colors.primaryHover else Colors.primary
        rect(color, size, borderColor = Colors.primaryDark, borderWidth = if (hovered) 0f else 2f)
        this.cursor = prevCursor + padding
        text(text)
        appendCursor(size)
    }

    fun rect(color: Color, size: Vector2F, borderColor: Color = color, borderWidth: Float = 0f) {
        res.primitiveQuadData.edit(quadIndex) {
            color(color)
            borderColor(borderColor)
            rect(cursor.x, cursor.y, size.x, size.y)
            atlasBounds(0f, 0f, 0f, 0f)
            this.borderWidth = borderWidth
            cornerRadius = 4f
        }
        quadIndex++
        appendCursor(size)
    }

    inline fun use(block: TinyGUI.() -> Unit) {
        if (!prepare()) {
            res.quadCount = 0
            return
        }
        apply(block)
        finish()
        reset()
    }

    fun finish() {
        //FIXME feels like this should add + 1 but that doesn't seem to render correctly?
        res.quadCount = quadIndex
    }

    inline fun horizontal(block: () -> Unit) {
        val prev = direction
        direction = Direction.HORIZONTAL
        block()
        direction = prev
    }
}
