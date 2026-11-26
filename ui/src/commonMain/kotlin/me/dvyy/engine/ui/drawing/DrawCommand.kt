package me.dvyy.engine.ui.drawing

import io.ygdrasil.webgpu.Color
import me.dvyy.engine.ui.theme.Colors
import me.dvyy.engine.ui.layout.Anchors

/**
 * A quad to draw for a layout node, part of a singly linked list (by index) of that node's pre or post draws.
 * Mirrors `UiQuad` minus the clip rect, which comes from the node when the command is written to the GPU buffer.
 */
class DrawCommand {
    /** Rect relative to the owning node until resolved. */
    var anchors = Anchors.Bounds

    /** Pixel offsets added to the anchored edges, kept unpacked so they aren't limited in range or precision. */
    var offsetLeft = 0f
    var offsetTop = 0f
    var offsetRight = 0f
    var offsetBottom = 0f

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

    /** Glyph bounds in the font atlas, as corners (x0, y0) to (x1, y1). */
    fun atlas(x0: Float, y0: Float, x1: Float, y1: Float) {
        atlasX0 = x0
        atlasY0 = y0
        atlasX1 = x1
        atlasY1 = y1
    }

    /** Pixel offsets added to the left, top, right and bottom anchored edges. */
    fun offsets(left: Float, top: Float, right: Float, bottom: Float) {
        offsetLeft = left
        offsetTop = top
        offsetRight = right
        offsetBottom = bottom
    }

    /** Resets every field to its default, call this when getting a command from a reusable list. */
    fun reset() {
        anchors = Anchors.Bounds
        offsets(0f, 0f, 0f, 0f)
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
