package me.dvyy.engine.ui.layout

import io.ygdrasil.webgpu.Color
import me.dvyy.engine.ui.Colors

/**
 * A quad to draw for a layout node, part of a singly linked list (by index) of that node's pre or post draws.
 * Mirrors `UiQuad` minus the clip rect, which comes from the node when the command is written to the GPU buffer.
 */
class DrawCommand {
    /** Rect relative to the owning node until resolved. */
    var x = 0f
    var y = 0f
    var width = 0f
    var height = 0f

    /** Colors are immutable, so storing references doesn't allocate. */
    var color: Color = Colors.transparent
    var borderColor: Color = Colors.transparent
    var borderWidth = 0f
    var cornerRadius = 0f

    /** Glyph bounds in the font atlas for text, all zero for plain rects. */
    var atlasX0 = 0f
    var atlasY0 = 0f
    var atlasX1 = 0f
    var atlasY1 = 0f

    /** Index of the next draw command in the same list, -1 at the end. */
    var next = -1

    fun rect(x: Float, y: Float, width: Float, height: Float) {
        this.x = x
        this.y = y
        this.width = width
        this.height = height
    }

    /** Glyph bounds in the font atlas, as corners (x0, y0) to (x1, y1). */
    fun atlas(x0: Float, y0: Float, x1: Float, y1: Float) {
        atlasX0 = x0
        atlasY0 = y0
        atlasX1 = x1
        atlasY1 = y1
    }

    /** Resets every field to its default, call this when getting a command from a reusable list. */
    fun reset() {
        x = 0f
        y = 0f
        width = 0f
        height = 0f
        color = Colors.transparent
        borderColor = Colors.transparent
        borderWidth = 0f
        cornerRadius = 0f
        atlasX0 = 0f
        atlasY0 = 0f
        atlasX1 = 0f
        atlasY1 = 0f
        next = -1
    }
}
