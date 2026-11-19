package me.dvyy.hyperbolic.ui

import me.dvyy.engine.ui.components.foundation.Align
import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.components.system.button
import me.dvyy.engine.ui.components.foundation.column
import me.dvyy.engine.ui.components.foundation.row
import me.dvyy.engine.ui.components.foundation.surface
import me.dvyy.engine.ui.components.foundation.text
import me.dvyy.engine.ui.layout.dp
import me.dvyy.hyperbolic.editor.tools.Tool

fun GUI.toolBar(currentTool: Tool, onChangeTool: (Tool) -> Unit) {
    val tools = Tool.entries
    surface(theme.surfaceContainer, padding = 4.dp) {
        withContentColor(theme.onSurface) {
            row(gap = 4.dp) {
                for (tool in tools) toolTile(tool, selected = tool == currentTool) { onChangeTool(tool) }
            }
        }
    }
}

private inline fun GUI.toolTile(tool: Tool, selected: Boolean, crossinline onClick: () -> Unit) {
    val colors = if (selected) theme.secondaryButton else theme.iconButton
    button(onClick = onClick, colors = colors) {
        layout.currentNode.clipsChildren = true
        column(align = Align.Center, width = 80.dp) {
            text(tool.icon.toString())
            text(tool.name)
        }
    }
}
