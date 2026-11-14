package me.dvyy.engine.ui.layout

import io.ygdrasil.webgpu.Color
import me.dvyy.engine.helpers.ReusableList
import me.dvyy.engine.ui.text.Font
import kotlin.math.round

class DrawScope(
    private val drawCommands: ReusableList<DrawCommand>,
) {
    var width: Float = 0f
        private set
    var height: Float = 0f
        private set
    var behind: Boolean = false
        private set

    private var node: LayoutNode = LayoutNode() // default to avoid null boxing

    fun update(behind: Boolean, node: LayoutNode) {
        this.behind = behind
        this.node = node
        width = node.width.toFloat()
        height = node.height.toFloat()
    }

    fun append(): DrawCommand {
        val index = drawCommands.size
        val listHead = if (behind) node.drawPre else node.drawPost
        val listTail = if (behind) node.drawPreTail else node.drawPostTail

        // Set pointer to beginning of linked list if it's not already set
        if (listHead == -1) {
            if (behind) node.drawPre = index
            else node.drawPost = index
        }

        // Update previous last reference to point to new
        if (listTail != -1) drawCommands[listTail].next = index
        // Always update node tail (used to figure out where the last node was without traversal)
        if (behind) node.drawPreTail = index else node.drawPostTail = index

        return drawCommands.append().apply { reset() }
    }
    fun append(block: DrawCommand.()-> Unit): DrawCommand {
        return append().apply(block)
    }

    fun rect(
        color: Color,
        borderColor: Color = color,
        x: Float = 0f,
        y: Float = 0f,
        width: Float = this.width,
        height: Float = this.height,
        borderWidth: Float = 0f,
        cornerRadius: Float = 0f,
    ) {
        append {
            this.color = color
            this.borderColor = borderColor
            this.borderWidth = borderWidth
            this.cornerRadius = cornerRadius
            rect(x, y, width, height)
            next = -1
        }
    }

    fun circle(
        centerX: Float,
        centerY: Float,
        radius: Float,
        color: Color,
        borderColor: Color = color,
        borderWidth: Float = 0f,
    ) =
        rect(color, borderColor, centerX - radius, centerY - radius, 2 * radius, 2 * radius, borderWidth, radius)


    fun textLine(
        text: String,
        font: Font,
        size: Float,
        color: Color,
        x: Float = 0f,
        y: Float = 0f,
        start: Int = 0,
        end: Int = text.length,
    ) {
        var penX = x
        val baseline = round(y + font.metrics.ascender * size)
        for (i in start until end) penX += glyph(penX, baseline, text[i], font, size, color)
    }

    /**
     * @return Horizontal advance for next glyph
     */
    fun glyph(
        x: Float,
        baseline: Float,
        char: Char,
        font: Font,
        size: Float,
        color: Color,
    ): Float {
        val glyph = font.glyph(char)
        val advance = glyph.advance * size
        val bounds = glyph.planeBounds ?: return advance
        val atlas = glyph.atlasBounds ?: return advance
        val fullWidth = font.atlas.width.toFloat()
        val fullHeight = font.atlas.height.toFloat()

        append {
            reset()
            rect(
                x + bounds.left * size,
                baseline - bounds.top * size,
                bounds.width * size,
                bounds.height * size,
            )
            atlas(
                atlas.left / fullWidth,
                1f - atlas.top / fullHeight,
                atlas.width / fullHeight,
                atlas.height / fullHeight,
            )
            this.color = color
        }
        return advance
    }
}