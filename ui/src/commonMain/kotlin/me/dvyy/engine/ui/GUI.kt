package me.dvyy.engine.ui

import androidx.collection.MutableIntList
import androidx.compose.ui.unit.IntOffset
import io.ygdrasil.webgpu.Color
import me.dvyy.engine.core.InputState
import me.dvyy.engine.helpers.ReusableList
import me.dvyy.engine.helpers.pop
import me.dvyy.engine.structs.invoke
import me.dvyy.engine.ui.components.foundation.DragDrop
import me.dvyy.engine.ui.drawing.DrawCommand
import me.dvyy.engine.ui.drawing.DrawScope
import me.dvyy.engine.ui.interaction.Interactions
import me.dvyy.engine.ui.layout.DensityContext
import me.dvyy.engine.ui.layout.Layout
import me.dvyy.engine.ui.layout.LayoutNode
import me.dvyy.engine.ui.render.UiResources
import me.dvyy.engine.ui.text.Font
import me.dvyy.engine.ui.text.Fonts
import me.dvyy.engine.ui.text.TextStyle
import me.dvyy.engine.ui.theme.Themes
import me.dvyy.generated.shaders.*
import me.dvyy.slang.structs.invoke

class GUI(
    val input: InputState,
    val res: UiResources,
) : DensityContext {
    // TODO automatic grow
    val drawCommands: ReusableList<DrawCommand> = ReusableList(::DrawCommand)
    val layout = Layout()
    val interactions = Interactions(layout)
    val dragDrop = DragDrop()
    val drawScope = DrawScope(drawCommands)
    var theme = Themes.dark
    var isFirstRun = true
    override val density: Float get() = layout.density

    // ---- Fonts ----
    lateinit var fonts: Fonts
        private set
    lateinit var font: Font

    var fontSize = 24f
    var defaultFontSize = 24f
    var contentColor: Color = theme.onSurface

    inline fun use(width: Int, height: Int, crossinline block: GUI.() -> Unit) {
        if (!prepare()) return
        res.drawData.clear()
        drawCommands.clear()
        interactions.reset()
        withContentColor(theme.onSurface) {
            layout.use(width, height) {
                block()
            }
        }
        resolve()
        dragDrop.endFrame(leftHeld = input.isLeftClick)
        interactions.updateState(
            position = if (input.hasCursorPos) IntOffset(input.cursorPos.x.toInt(), input.cursorPos.y.toInt()) else null,
            clicked = input.leftPressPos != null,
            dragging = input.isLeftClick,
            keyboardEvents = input.keyboardEvents,
        )
        isFirstRun = false
    }

    /** Returns false while the font atlas is still loading, in which case nothing should be drawn. */
    fun prepare(): Boolean {
        fonts = res.fonts.getOrNull() ?: return false
        font = fonts.default
        return true
    }

    inline fun drawBehind(block: DrawScope.() -> Unit) {
        drawScope.apply {
            update(behind = true, layout.currentNode)
            block()
        }
    }

    inline fun drawOver(block: DrawScope.() -> Unit) {
        drawScope.apply {
            update(behind = false, layout.currentNode)
            block()
        }
    }

    inline fun provideTextStyle(font: TextStyle, crossinline block: () -> Unit) {
        val prev = this.font
        val size = this.fontSize
        font.font?.let { this.font = it }
        font.fontSize?.let { this.fontSize = it }
        block()
        this.font = prev
        this.fontSize = size
    }

    inline fun withContentColor(color: Color, block: () -> Unit) {
        val prev = contentColor
        contentColor = color
        try {
            block()
        } finally {
            contentColor = prev
        }
    }

    /**
     * Resolve layout, then convert draw commands to absolute positions and materialize them.
     * Walk the linked lists for drawing behind and in front.
     * For front draws we add the current node id to a stack.
     * This is also where objects that are fully clipped get ignored.
     */
    /** Stack of node indices whose post draws are pending, reused across frames. */
    private val drawPost = MutableIntList()

    @PublishedApi
    internal fun resolve() {
        drawPost.clear()
        layout.layers.forEach { nodes ->
            nodes.forEachIndexed { n, node ->
                //TODO if node.clipEmpty, we can skip right to end since children will all be clipped,
                // draw previous node's post children if we're past its end (i.e. all its children have been drawn)
                while (drawPost.isNotEmpty() && nodes[drawPost.last()].end <= n) {
                    val postNode = drawPost.pop()
                    drawList(nodes[postNode].drawPost, nodes[postNode])
                }

                // draw before our children
                drawList(node.drawPre, nodes[n])

                // Add our post draw to the stack if we have any
                if (node.drawPost != -1) {
                    drawPost.add(n)
                }
            }
            // Draw any remaining post calls that haven't been drawn yet
            while (drawPost.isNotEmpty()) {
                val nodeId = drawPost.pop()
                drawList(nodes[nodeId].drawPost, nodes[nodeId])
            }
        }
    }

    private fun drawList(commandHead: Int, node: LayoutNode) {
        if (!node.isVisible) return
        var index = commandHead
        while (index != -1) {
            val drawCommand = drawCommands[index]
            // we need the resolved layout node for clip bounds and offsetting our local coordinates to absolutes
            val layoutNode = node
            val width = layoutNode.width
            val height = layoutNode.height
            val anc = drawCommand.anchors
            res.drawData.append {
                val x = width * anc.left + drawCommand.offsetLeft
                val y = height * anc.top + drawCommand.offsetTop
                val w = width * anc.right + drawCommand.offsetRight - x
                val h = height * anc.bottom + drawCommand.offsetBottom - y
                rect(x + layoutNode.x, y + layoutNode.y, w, h)
                color(drawCommand.color)
                borderColor(drawCommand.borderColor)
                atlasBounds(drawCommand.atlasX0, drawCommand.atlasY0, drawCommand.atlasX1, drawCommand.atlasY1)
                cornerRadius = drawCommand.cornerRadius
                borderWidth = drawCommand.borderWidth
                // node's layout bounds are clip bounds, draw commands can escape these, but should visually be clipped
                clip(node.clipX.toFloat(), node.clipY.toFloat(), node.clipRight.toFloat(), node.clipBottom.toFloat())
            }
            index = drawCommand.next
        }
    }
}
