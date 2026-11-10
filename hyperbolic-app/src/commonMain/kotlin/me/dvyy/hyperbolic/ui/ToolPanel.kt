package me.dvyy.hyperbolic.ui

import me.dvyy.engine.ui.Align
import me.dvyy.engine.ui.Col
import me.dvyy.engine.ui.Colors
import me.dvyy.engine.ui.Padding
import me.dvyy.engine.ui.Sizing
import me.dvyy.engine.ui.TinyGUI
import me.dvyy.hyperbolic.editor.tools.Tool

/** Width of each tool's tile, kept the same so the tiles line up in columns as they wrap. */
private const val TILE_WIDTH = 72f

/** Grid of tools with their names under them, as many per row as fit the panel's width. */
fun TinyGUI.toolPanel(currentTool: Tool, onChangeTool: (Tool) -> Unit) {
    row(width = Sizing.Grow, alignY = Align.Start, wrap = true) {
        for (tool in Tool.entries) toolTile(tool, selected = tool == currentTool) { onChangeTool(tool) }
    }
}

private inline fun TinyGUI.toolTile(tool: Tool, selected: Boolean, onClick: () -> Unit) {
    val id = idFor(tool.label)
    if (clicked(id)) onClick()
    val hovered = isHovered(id)
    val contentColor = color(if (selected) Col.FieldActive else Col.Text)
    column(
        width = Sizing.Fit(TILE_WIDTH), alignX = Align.Center, gap = 2f, padding = Padding(top = padY, bottom = padY), id = id,
        color = when {
            selected -> color(Col.Field)
            hovered -> color(Col.FieldHover)
            else -> Colors.transparent
        },
    ) {
        withFont(fonts.default, 32f) { text(tool.icon.toString(), textColor = contentColor) }
        withFont(fonts.default, 15f) { wrappedText(tool.label, Sizing.Fixed(TILE_WIDTH - 2 * padX), Align.Center, contentColor) }
    }
}
