package me.dvyy.engine.ui.layout

import androidx.compose.ui.unit.Constraints
import io.ygdrasil.webgpu.Color
import korlibs.io.dynamic.dyn
import me.dvyy.engine.helpers.IntStack
import me.dvyy.engine.helpers.ReusableList
import me.dvyy.engine.structs.invoke
import me.dvyy.engine.ui.Colors
import me.dvyy.engine.ui.Fonts
import me.dvyy.engine.ui.Tailwind
import me.dvyy.engine.ui.UiResources
import me.dvyy.engine.ui.text.Font
import me.dvyy.generated.shaders.*
import kotlin.math.ceil
import kotlin.math.max

class GUI(
    val res: UiResources,
) {
    val drawCommands: ReusableList<DrawCommand> = ReusableList(::DrawCommand)
    val layout = Layout()
    val drawScope = DrawScope(drawCommands)

    // ---- Fonts ----

    /** Available after [prepare] returns true. */
    lateinit var fonts: Fonts
        private set

    /** Font and size used to measure and draw text, swapped with [withFont]. Reset every frame. */
    lateinit var font: Font
    var fontSize = 20f

    /** Size [fontSize] starts at every frame, in [fonts]' default font. */
    var defaultFontSize = 20f

    inline fun use(width: Int, height: Int, block: GUI.() -> Unit) {
        if (!prepare()) return
        res.drawData.clear()
        drawCommands.clear()
        layout.use(width, height) {
            block()
        }
        resolve()
    }

    /** Returns false while the font atlas is still loading, in which case nothing should be drawn. */
    fun prepare(): Boolean {
        fonts = res.fonts.getOrNull() ?: return false
        font = fonts.default
        return true
    }

    context(self: NodeContext)
    inline fun drawBehind(block: DrawScope.() -> Unit) {
        drawScope.apply {
            update(behind = true, layout.currentNode)
            block()
        }
    }

    context(self: NodeContext)
    inline fun drawOver(block: DrawScope.() -> Unit) {
        drawScope.apply {
            update(behind = false, layout.currentNode)
            block()
        }
    }

    fun text(
        text: String,
//        softWrap: Boolean = true,
    ) = layout.node(Wrap, Wrap) {
        //TODO text measurement and wrapping
        val width = ceil(font.textWidth(text, fontSize)).toInt()
        val height = ceil(font.lineHeight(fontSize)).toInt()
        layout(width, height)
        drawBehind {
            textLine(text, font, defaultFontSize, Tailwind.white)
        }
    }

    inline fun surface(
        color: Color,
        width: Length = Wrap,
        height: Length = Wrap,
        borderColor: Color = Colors.transparent,
        borderPx: Float = 0f,
        cornerRadius: Float = 4f,
        padding: Int = 0,
        crossinline content: () -> Unit,
    ) = layout.node(width, height) {
        var maxW = 0
        var maxH = 0
        currentNode.onChildClosed = { w, h -> maxW = max(maxW, w); maxH = max(maxH, h) }
        contentConstraints = Constraints(0, contentConstraints.maxWidth - padding * 2, 0, contentConstraints.maxHeight - padding * 2)
        content()
        layout(maxW, maxH)
        forEachChild {
            it.x = padding
            it.y = padding
        }
        currentNode.width += 2 * padding
        currentNode.height += 2 * padding
        drawBehind {
            rect(color, borderColor, cornerRadius = cornerRadius, borderWidth = borderPx)
        }
    }

    inline fun column(width: Length = Wrap, height: Length = Wrap, align: Align = Align.START, crossinline content: () -> Unit) = layout.node(width, height) { // allocates element
        var maxWidth = 0
        var height = 0
        currentNode.onChildClosed = { w, h ->
            height += h
            maxWidth = max(maxWidth, w)
            // TODO update remaining constraints
        }
        content()
        var currHeight = 0
        // need to resolve actual width/height at this point (ex. we might choose to wrap children or fill max width, which can affect placement, ex. if placing evenly spaced items)
        layout(maxWidth, height)
        forEachChild { child ->
            // place children (their x,y coordinates are relative to the parent at this stage)
            child.y = currHeight
            currHeight += child.height
            when (align) {
                Align.START -> {}
                Align.END -> child.x = maxWidth - child.width
                Align.CENTER -> child.x = (maxWidth - child.width) / 2
            }
        }
    }

    inline fun button(onClick: () -> Unit, width: Length = Wrap, height: Length = Wrap, crossinline content: () -> Unit) {
        surface(Colors.primary, borderColor = Colors.primaryDark, padding = 4) {
            content()
        }
    }
    /**
     * Resolve layout, then convert draw commands to absolute positions and materialize them.
     * Walk the linked lists for drawing behind and in front.
     * For front draws we add the current node id to a stack.
     * This is also where objects that are fully clipped get ignored.
     */
    @PublishedApi
    internal fun resolve() {
        val drawPost = IntStack()
        layout.nodes.forEachIndexed { n, node ->
            // draw previous node's post children if we're past its end (i.e. all its children have been drawn)
            while (drawPost.isNotEmpty() && layout.nodes[drawPost.peek()].end <= n) {
                val postNode = drawPost.pop()
                drawList(layout.nodes[postNode].drawPost, postNode)
            }

            // draw before our children
            drawList(node.drawPre, n)

            // Add our post draw to the stack if we have any
            if (node.drawPost != -1) {
                drawPost.push(n)
            }
        }
        // Draw any remaining post calls that haven't been drawn yet
        while (drawPost.isNotEmpty()) {
            val nodeId = drawPost.pop()
            drawList(layout.nodes[nodeId].drawPost, nodeId)
        }
    }

    private fun drawList(commandHead: Int, node: Int) {
        var index = commandHead
        while (index != -1) {
            val drawCommand = drawCommands[index]
            // we need the resolved layout node for clip bounds and offsetting our local coordinates to absolutes
            val layoutNode = layout.nodes[node]

            res.drawData.append {
                rect(drawCommand.x + layoutNode.x, drawCommand.y + layoutNode.y, drawCommand.width, drawCommand.height)
                color(drawCommand.color)
                borderColor(drawCommand.borderColor)
                atlasBounds(drawCommand.atlasX0, drawCommand.atlasY0, drawCommand.atlasX1, drawCommand.atlasY1)
                cornerRadius = drawCommand.cornerRadius
                borderWidth = drawCommand.borderWidth
                // node's layout bounds are clip bounds, draw commands can escape these, but should visually be clipped
                clip(layoutNode.x.toFloat(), layoutNode.y.toFloat(), layoutNode.x.toFloat() + layoutNode.width.toFloat(), layoutNode.y.toFloat() + layoutNode.height.toFloat())
            }
            index = drawCommand.next
        }
    }
}

enum class Align {
    START, CENTER, END
}