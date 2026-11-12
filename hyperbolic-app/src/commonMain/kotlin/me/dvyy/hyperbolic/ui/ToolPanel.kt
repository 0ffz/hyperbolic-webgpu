package me.dvyy.hyperbolic.ui

import me.dvyy.engine.ui.Align
import me.dvyy.engine.ui.Col
import me.dvyy.engine.ui.PanelResize
import me.dvyy.engine.ui.Rect
import me.dvyy.engine.ui.Rest
import me.dvyy.engine.ui.Side
import me.dvyy.engine.ui.TinyGUI
import me.dvyy.hyperbolic.editor.tools.Tool
import kotlin.math.round

/** Width of each tool's tile, kept the same so the tiles line up in columns. */
private const val TILE_WIDTH = 72f
private const val ICON_SIZE = 32f
private const val LABEL_SIZE = 15f

/** Gap between the action bar and the bottom of the screen. */
private const val BAR_MARGIN = 8f

/**
 * Action bar centered at the bottom of the current container's [space]: one row of tools with their names under them.
 * Doesn't take up any of that space, so things can still be placed under it.
 */
fun TinyGUI.toolBar(currentTool: Tool, onChangeTool: (Tool) -> Unit) {
    val tools = Tool.entries
    // Panels can't fit their width, and Fit heights only grow down from the top, so measure the bar up front
    val width = tools.size * TILE_WIDTH + (tools.size - 1) * itemSpacing + 2 * padX
    val height = tools.maxOf { tileHeight(it) } + 2 * padY
    val area = space
    val x0 = round(area.x0 + (area.width - width) / 2)
    val y1 = area.y1 - BAR_MARGIN
    // Laid out in its own rect rather than placed, so it doesn't cut anything off the container
    within(Rect(x0, y1 - height, x0 + width, y1)) {
        panel("Tools", width, height, resize = PanelResize.None, movable = false, header = false) {
            row(height = Rest) {
                for (tool in tools) toolTile(tool, selected = tool == currentTool) { onChangeTool(tool) }
            }
        }
    }
}

private fun TinyGUI.tileHeight(tool: Tool): Float {
    var height = 2 * padY + 2f
    withFont(fonts.default, ICON_SIZE) { height += lineHeight }
    withFont(fonts.default, LABEL_SIZE) { height += wrappedTextHeight(tool.label, TILE_WIDTH - 2 * padX) }
    return height
}

private inline fun TinyGUI.toolTile(tool: Tool, selected: Boolean, onClick: () -> Unit) {
    val r = place(TILE_WIDTH, Rest)
    if (clicked(r)) onClick()
    val fill = when {
        selected -> color(Col.Field)
        isHovered(r) -> color(Col.FieldHover)
        else -> null
    }
    if (fill != null) canvas.rect(r, fill)
    val contentColor = color(if (selected) Col.FieldActive else Col.Text)
    within(r.inset(padX, padY), Side.Top, gap = 2f) {
        withFont(fonts.default, ICON_SIZE) { text(tool.icon.toString(), alignX = Align.Center, textColor = contentColor) }
        withFont(fonts.default, LABEL_SIZE) { wrappedText(tool.label, alignX = Align.Center, textColor = contentColor) }
    }
}
