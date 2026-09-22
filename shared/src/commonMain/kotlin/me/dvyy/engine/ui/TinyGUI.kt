package me.dvyy.engine.ui

import io.ygdrasil.webgpu.Color
import korlibs.math.geom.Size2F
import korlibs.math.geom.Vector2F
import me.dvyy.engine.core.InputState
import me.dvyy.memorysegment.invoke

enum class Direction {
    VERTICAL, HORIZONTAL
}

class TinyGUI(val res: UiResources, private val inputState: InputState) {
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

    fun withClick(position: Vector2F) {
        clickPos = position
    }

    fun appendCursor(size: Size2F) {
        cursor = if (direction == Direction.VERTICAL) cursor.copy(y = cursor.y + size.height)
        else cursor.copy(x = cursor.x + size.width)
    }

    val fontSize = 24
    fun calcTextSize(text: String): Size2F {
        val text = text.map { char -> res.atlas.glyphs.first { it.unicode == char.code } }
        val maxHeight = text.maxOf { it.planeBounds?.height ?: 0.0 }.toFloat() * fontSize
        val totalWidth = text.sumOf { it.advance }.toFloat() * fontSize
        return Size2F(totalWidth, maxHeight)
    }

    fun text(text: String) {
        val text = text.map { char -> res.atlas.glyphs.first { it.unicode == char.code } }
        var xOffset = cursor.x
        var totalWidth = 0f
        val ascender = (res.atlas.metrics.ascender * fontSize).toFloat()
        val maxHeight = text.maxOf { it.planeBounds?.height ?: 0.0 }.toFloat() * fontSize
        res.primitiveQuadData.also {
            text.forEach { glyph ->
                val advance = glyph.advance.toFloat() * fontSize
                xOffset += advance
                val bounds = glyph.planeBounds ?: return@forEach
                val width = bounds.width.toFloat() * fontSize
                val height = bounds.height.toFloat() * fontSize
                totalWidth += width
                it[quadIndex] {
                    rect {
                        //TODO correctly skip adding triangles for whitespace but advance
                        x = xOffset - advance; y = cursor.y + ascender - bounds.top.toFloat() * fontSize; z = width; w = height
                    }
                    color { x = 1f; y = 1f; z = 1f; w = 1f }
                    atlasBounds {
                        val atlasBounds = glyph.atlasBounds ?: return@atlasBounds
                        val width = res.atlas.atlas.width.toFloat()
                        val height = res.atlas.atlas.height.toFloat()
                        x = atlasBounds.left.toFloat() / width
                        y = 1f - atlasBounds.top.toFloat() / height
                        z = atlasBounds.width.toFloat() / width
                        w = atlasBounds.height.toFloat() / height
                    }
                }
                quadIndex++
            }
        }
        val size = Size2F(totalWidth, maxHeight)
        appendCursor(size)
        //TODO add text mesh
        //TODO measure text size
    }

    fun isInBounds(position: Vector2F?, cursor: Vector2F, size: Size2F): Boolean {
        return position != null && position.x in cursor.x..(cursor.x + size.width) && position.y in cursor.y..(cursor.y + size.height)
    }

    inline fun button(text: String, color: Color, onClick: () -> Unit) {
        val prevCursor = cursor
        val size = calcTextSize(text)
        if (isInBounds(clickPos, cursor, size)) {
            onClick()
            clickPos = null
        }
        rect(color, size)
        this.cursor = prevCursor
        text(text)
    }

    fun rect(color: Color, size: Size2F) {
        res.primitiveQuadData[quadIndex].apply {
            color(color)
            rect {
                x = cursor.x
                y = cursor.y
                z = size.width
                w = size.height
            }
            atlasBounds {
                x = 0f; y = 0f; z = 0f; w = 0f;
            }
        }
        quadIndex++
        appendCursor(size)
    }

    inline fun use(block: TinyGUI.() -> Unit) {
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
