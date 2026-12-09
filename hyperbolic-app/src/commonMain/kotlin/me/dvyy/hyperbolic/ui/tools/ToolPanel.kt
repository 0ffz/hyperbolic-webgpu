package me.dvyy.hyperbolic.ui.tools

import androidx.collection.ObjectList
import androidx.compose.ui.geometry.Size
import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.components.foundation.*
import me.dvyy.engine.ui.components.system.button
import me.dvyy.engine.ui.interaction.Interaction
import me.dvyy.engine.ui.layout.Fill
import me.dvyy.engine.ui.layout.Wrap
import me.dvyy.engine.ui.layout.dp
import me.dvyy.engine.ui.text.Lucide
import me.dvyy.engine.ui.text.TextStyle
import me.dvyy.hyperbolic.editor.tools.Tool

fun GUI.toolBar(currentTool: Tool, onChangeTool: (Tool) -> Unit) {
    surface(padding = 4.dp, color = theme.surfaceContainerHigh) {
        blockPointer()
        withContentColor(theme.onSurface) {
            column(gap = 4.dp) {
                for ((tool, subtools) in Tool.toolPanel) {
                    toolTile(tool, subtools, currentTool, onChangeTool)
                }
            }
        }
    }
}

private inline fun GUI.toolTile(
    tool: Tool,
    subtools: ObjectList<Tool>,
    currentTool: Tool,
    crossinline onChangeTool: (Tool) -> Unit,
) {
    // A tile is selected when either its main tool or one of its subtools is active,
    // and it then shows whichever of those is active.
    val selected = tool == currentTool || subtools.contains(currentTool)
    val shown = if (selected) currentTool else tool
    val colors = if (selected) theme.secondaryButton else theme.iconButton
    val source = interactions.peek()
    button(onClick = {
        if (selected) source.focused = !source.focused
        else onChangeTool(tool)
    }, colors = colors) {
        if (source.focused && selected && subtools.isNotEmpty()) {
            toolPopup {
                surface(padding = 4.dp, color = theme.surfaceContainerLow, borderColor = theme.outlineVariant, borderPx = 1.5f) {
                    blockPointer(clearFocus = false)
                    column(gap = 4.dp) {
                        // Include the main tool so we can switch back to it once a subtool is picked.
                        subtoolOption(tool, currentTool, source, onChangeTool)
                        subtools.forEach { sub -> subtoolOption(sub, currentTool, source, onChangeTool) }
                    }
                }
            }
        }
        layout.currentNode.clipsChildren = true
        // box sizes to its largest child (the column), so the arrow lands in the tile's bottom-right corner.
        box(alignX = Align.End, alignY = Align.Center) {
            column(align = Align.Center, width = 80.dp) {
                text(shown.icon.toString())
                provideTextStyle(TextStyle(fontSize = fontSize * 0.75f)) {
                    text(shown.name)
                }
            }
            if (subtools.isNotEmpty()) provideTextStyle(TextStyle(fontSize = fontSize * 0.8f)) {
                text(Lucide.ChevronRight.toString(), color = contentColor)
            }
        }
    }
}

private inline fun GUI.subtoolOption(
    option: Tool,
    currentTool: Tool,
    source: Interaction,
    crossinline onChangeTool: (Tool) -> Unit,
) {
    //FIXME seems we get a cpu spike when this popup opens?
    button(onClick = {
        onChangeTool(option)
        source.focused = false
    }, colors = if (option == currentTool) theme.secondaryButton else theme.iconButton, width = Fill) {
        text("${option.icon} ${option.label}")
    }
}

private inline fun GUI.toolPopup(crossinline content: () -> Unit) {
    popup(Size(1f, 0.5f), Size(0f, -0.5f)) {
        row(width = Wrap.atMost(200.dp)) {
            spacer(width = 10.dp)
            content()
        }
    }
}