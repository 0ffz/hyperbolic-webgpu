package me.dvyy.hyperbolic.ui

import me.dvyy.engine.ui.Align
import me.dvyy.engine.ui.Col
import me.dvyy.engine.ui.Rest
import me.dvyy.engine.ui.Side
import me.dvyy.engine.ui.TinyGUI
import me.dvyy.hyperbolic.editor.tools.Tool
import kotlin.math.max

/** Width of each tool's tile, kept the same so the tiles line up in columns. */
private const val TILE_WIDTH = 72f
private const val ICON_SIZE = 32f
private const val LABEL_SIZE = 15f

/** Grid of tools with their names under them, as many per row as fit the panel's width. */
fun TinyGUI.toolPanel(currentTool: Tool, onChangeTool: (Tool) -> Unit) {
    val perRow = max(1, ((space.width + itemSpacing) / (TILE_WIDTH + itemSpacing)).toInt())
    for (tools in Tool.entries.chunked(perRow)) {
        // Rows don't know how tall their children are, so measure the tallest tile up front
        row(height = tools.maxOf { tileHeight(it) }) {
            for (tool in tools) toolTile(tool, selected = tool == currentTool) { onChangeTool(tool) }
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
