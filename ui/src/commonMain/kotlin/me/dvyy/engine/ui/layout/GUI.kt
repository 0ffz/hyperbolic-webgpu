package me.dvyy.engine.ui.layout

import androidx.collection.mutableLongIntMapOf
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import io.ygdrasil.webgpu.Color
import me.dvyy.engine.core.InputState
import me.dvyy.engine.helpers.IntStack
import me.dvyy.engine.helpers.ReusableList
import me.dvyy.engine.structs.invoke
import me.dvyy.engine.ui.Colors
import me.dvyy.engine.ui.Fonts
import me.dvyy.engine.ui.UiResources
import me.dvyy.engine.ui.text.Font
import me.dvyy.engine.ui.theme.Themes
import me.dvyy.generated.shaders.*
import kotlin.math.ceil
import kotlin.math.max

class GUI(
    val input: InputState,
    val res: UiResources,
) {
    val drawCommands: ReusableList<DrawCommand> = ReusableList(::DrawCommand)
    val layout = Layout()
    val interactions = Interactions(layout)
    val drawScope = DrawScope(drawCommands)
    var theme = Themes.dark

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
        interactions.updateState(IntOffset(input.cursorPos.x.toInt(), input.cursorPos.y.toInt()), input.leftPressPos != null)
    }

    class Interactions(val layout: Layout) {
        val map = mutableLongIntMapOf()
        private var clickedId: Int = -1
        private var hoveredId: Int = -1
        val unhandledClick: Boolean get() = clickedId == -1

        //TODO seed should be taken from child number relative to parent/total order?
        fun hashKey(key: String, seed: Long = 1): Long {
            var h = seed xor -0x340d631b7bdddcdbL          // FNV-1a 64-bit offset basis
            for (i in key.indices) {
                h = h xor key[i].code.toLong()
                h *= 0x100000001b3L                         // FNV prime
            }
            return h
        }

        fun source(id: String) {
            val key = hashKey(id)
            map[key] = layout.currentNode.index
        }

        fun hovered(id: String): Boolean = map.getOrDefault(hashKey(id), -1) == hoveredId
        fun clicked(id: String): Boolean = map.getOrDefault(hashKey(id), -1) == clickedId

        fun updateState(position: IntOffset, clicked: Boolean) {
            var lastId = -1
            val (x, y) = position
            map.forEachValue { id ->
                val node = layout.nodes[id]
                if (lastId < id && x - node.x in 0..node.width && y - node.y in 0..node.height) {
                    lastId = id
                }
            }
            clickedId = if (clicked) lastId else -1
            hoveredId = lastId
        }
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

    fun text(
        text: String,
        color: Color = contentColor, //TODO local text color
//        softWrap: Boolean = true,
    ) = layout.node(Wrap, Wrap) {
        //TODO text measurement and wrapping
        val width = ceil(font.textWidth(text, fontSize)).toInt()
        val height = ceil(font.lineHeight(fontSize)).toInt()
        layout(width, height)
        drawBehind {
            textLine(text, font, defaultFontSize, color)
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
        contentConstraints = Constraints(0, (contentConstraints.maxWidth - padding * 2).coerceAtLeast(0), 0, (contentConstraints.maxHeight - padding * 2).coerceAtLeast(0))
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

    inline fun row(
        width: Length = Wrap,
        height: Length = Wrap,
        gap: Int = 0,
        align: Align = Align.START,
        crossinline content: () -> Unit,
    ) = directional(true, width, height, gap, align, content)

    inline fun column(
        width: Length = Wrap,
        height: Length = Wrap,
        gap: Int = 0,
        align: Align = Align.START,
        crossinline content: () -> Unit,
    ) = directional(false, width, height, gap, align, content)

    inline fun directional(
        horizontal: Boolean,
        width: Length = Wrap,
        height: Length = Wrap,
        gap: Int = 0,
        align: Align = Align.START,
        crossinline content: () -> Unit,
    ) = layout.node(width, height) { // allocates element
        var maxSecondarySize = 0
        var mainSize = 0
        currentNode.onChildClosed = { w, h ->
            mainSize += if (horizontal) w else h
            mainSize += gap
            maxSecondarySize = max(maxSecondarySize, if (horizontal) h else w)
            // TODO update remaining constraints
        }
        if(currentNode.end != currentNode.index + 1) mainSize -= gap
        content()
        var currMain = 0
        // need to resolve actual width/height at this point (ex. we might choose to wrap children or fill max width, which can affect placement, ex. if placing evenly spaced items)
        if (horizontal) layout(mainSize, maxSecondarySize)
        else layout(maxSecondarySize, mainSize)
        forEachChild { child ->
            // place children (their x,y coordinates are relative to the parent at this stage)
            val childMain = if (horizontal) child.width else child.height
            val childCross = if (horizontal) child.height else child.width
            if (horizontal) child.x = currMain else child.y = currMain
            currMain += childMain

            val offset = when (align) {
                Align.START -> 0
                Align.END -> maxSecondarySize - childCross
                Align.CENTER -> (maxSecondarySize - childCross) / 2
            }
            if(child.end != -1) currMain += gap
            if (horizontal) child.y = offset else child.x = offset
        }
    }

    var contentColor: Color = theme.onSurface

    inline fun withContentColor(color: Color, crossinline block: () -> Unit) {
        val prev = contentColor
        contentColor = color
        block()
        contentColor = prev
    }

    inline fun button(
        id: String,
        onClick: () -> Unit,
        width: Length = Wrap,
        height: Length = Wrap,
        colors: ButtonColors = Colors.primaryButton,
        crossinline content: () -> Unit,
    ) {
        val isHovered = interactions.hovered(id)
        val color = /*if (isHovered) Colors.primaryLight else*/ colors.containerColor
        surface(color, width, height, padding = 4) {
            interactions.source(id)
            withContentColor(colors.contentColor) {
                content()
            }
            if(isHovered) drawOver { rect(colors.contentColor.copy(a = 0.08), cornerRadius = 4f) }
        }
        if (interactions.clicked(id)) onClick()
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
            val width = layoutNode.width
            val height = layoutNode.height
            val anc = drawCommand.anchors
            val off = drawCommand.offsets
            res.drawData.append {
                val x = width * anc.left + off.left
                val y = height * anc.top + off.top
                val w = width * anc.right + off.right - x
                val h = height * anc.bottom + off.bottom - y
                rect(x + layoutNode.x, y + layoutNode.y, w, h)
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

class ButtonColors(
    val containerColor: Color,
    val contentColor: Color,
    val disabledContainerColor: Color,
    val disabledContentColor: Color,
)