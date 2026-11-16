package me.dvyy.engine.ui.layout

import androidx.collection.mutableLongIntMapOf
import androidx.collection.mutableLongLongMapOf
import androidx.compose.ui.geometry.Size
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
import me.dvyy.engine.ui.components.inputSurface
import me.dvyy.engine.ui.icons.Lucide
import me.dvyy.engine.ui.layout.Layout.Companion.mix
import me.dvyy.engine.ui.text.Font
import me.dvyy.engine.ui.theme.Themes
import me.dvyy.generated.shaders.*
import kotlin.jvm.JvmInline
import kotlin.math.ceil
import kotlin.math.max

class GUI(
    val input: InputState,
    val res: UiResources,
) {
    // TODO automatic grow
    val drawCommands: ReusableList<DrawCommand> = ReusableList(::DrawCommand)
    val layout = Layout()
    val interactions = Interactions(layout)
    val drawScope = DrawScope(drawCommands)
    var theme = Themes.dark
    var isFirstRun = true

    // ---- Fonts ----

    /** Available after [prepare] returns true. */
    lateinit var fonts: Fonts
        private set

    /** Font and size used to measure and draw text, swapped with [withFont]. Reset every frame. */
    lateinit var font: Font
    var fontSize = 24f

    /** Size [fontSize] starts at every frame, in [fonts]' default font. */
    var defaultFontSize = 24f
    var contentColor: Color = theme.onSurface

    inline fun use(width: Int, height: Int, block: GUI.() -> Unit) {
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
        interactions.updateState(
            position = IntOffset(input.cursorPos.x.toInt(), input.cursorPos.y.toInt()),
            clicked = input.leftPressPos != null,
            typed = input.textInput,
        )
        isFirstRun = false
    }


    val Interactions.Interaction.clicked: Boolean get() = interactions.clickedId == id
    val Interactions.Interaction.hovered: Boolean get() = interactions.hoveredId == id
    var Interactions.Interaction.focused: Boolean
        get() = interactions.focusedId == id
        set(value) {
            if (value) interactions.focusedId = id else if (interactions.focusedId == id) interactions.focusedId = -1
        }
    val Interactions.Interaction.typed: String? get() = if (!focused) null else interactions.typed
    inline fun Interactions.Interaction.onTyped(block: (String) -> Unit) {
        val typed = typed
        if (!typed.isNullOrEmpty()) block(typed)
    }

    val NoInteraction = Interactions.Interaction(-1)

    class Interactions(val layout: Layout) {
        val map = mutableLongIntMapOf()
        val layers = mutableLongIntMapOf()
        val nameToId = mutableLongLongMapOf()
        var clickedId: Long = -1
        var hoveredId: Long = -1
        var focusedId: Long = -1
        val unhandledClick: Boolean get() = clickedId == -1L
        var typed: String? = null

        fun hashKey(key: String, seed: Long = 1): Long {
            var h = seed xor -0x340d631b7bdddcdbL          // FNV-1a 64-bit offset basis
            for (i in key.indices) {
                h = h xor key[i].code.toLong()
                h *= 0x100000001b3L                         // FNV prime
            }
            return h
        }

        @JvmInline
        value class Interaction(val id: Long) {
        }

        fun reset() {
            map.clear()
            layers.clear()
            // nameToId deliberately not cleared since we may depend on an id defined later in the UI (we read the previous frame's data so this is not an issue)
        }

        /** Get the next node's interaction. */
        fun peek(): Interaction {
            val cur = layout.currentNode
            val count = if (cur.layer == layout.layer) cur.childCount + 1 else cur.childCount
            //TODO move logic out to a function, this mix,mix needs to be exactly the same logic used for calculating the next node's id
            return Interaction(mix(mix(cur.interactionId, layout.layer.toLong()), count.toLong()))
        }

        fun get(named: String): Interaction {
            return Interaction(nameToId.getOrDefault(hashKey(named), Long.MIN_VALUE))
        }

        fun source(): Interaction {
            //TODO should be unique per layer
            val key = layout.currentNode.interactionId
            map[key] = layout.currentNode.index //TODO pack into one long
            layers[key] = layout.currentNode.layer
            return Interaction(key)
        }

        fun source(named: String): Interaction {
            val source = source()
            nameToId[hashKey(named)] = source.id
            return source
        }

        private var prevFocused = focusedId
        fun updateState(
            position: IntOffset,
            clicked: Boolean,
            typed: StringBuilder,
        ) {
            var lastIndex = -1
            var lastLayer = 0
            var interactionId = -1L
            val (x, y) = position
            map.forEachKey { key ->
                val id = map[key]
                val layer = layers[key]
                val node = layout.layers[layer][id]
                if ((lastLayer < layer || (lastLayer == layer && lastIndex < id)) && x - node.x in 0..<node.width && y - node.y in 0..<node.height) {
                    lastIndex = id
                    lastLayer = layer
                    interactionId = node.interactionId
                }
            }
            this.typed = typed.toString()
            clickedId = if (clicked) interactionId else -1
            hoveredId = interactionId
            if (clicked && clickedId == -1L) focusedId = -1L
            prevFocused = focusedId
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
        //TODO allow passing text styles similar to m3
        color: Color = contentColor, //TODO local text color
        font: Font = this.font,
//        softWrap: Boolean = true,
    ) = layout.node(Wrap, Wrap) {
        //TODO text measurement and wrapping
        val width = ceil(font.textWidth(text, fontSize)).toInt()
        val height = ceil(font.lineHeight(fontSize)).toInt()
        layout(width, height)
        //TODO long text does not clip correctly, figure out how to extend clipping system to support this
        drawBehind {
            textLine(text, font, defaultFontSize, color)
        }
    }

    inline fun surface(
        color: Color, //TODO tonal elevation system
        width: Length = Wrap,
        height: Length = Wrap,
        borderColor: Color = Colors.transparent,
        borderPx: Float = 0f,
        cornerRadius: Float = 6f,
        padding: Int = 0,
        crossinline content: () -> Unit,
    ) = layout.node(width, height) {
        var maxW = 0
        var maxH = 0
        currentNode.onChildClosed = { w, h -> maxW = max(maxW, w); maxH = max(maxH, h) }
        // FIXME: this only gets applied to first child, since on close constraints are read back from parent, not here
        //  most likely update to a separate property on this node for children to read
        contentConstraints = Constraints(0, (contentConstraints.maxWidth - padding * 2).coerceAtLeast(0), 0, (contentConstraints.maxHeight - padding * 2).coerceAtLeast(0))
        content()
        layout(maxW + 2 * padding, maxH + 2 * padding)
        forEachChild {
            it.x = padding
            it.y = padding
        }
        drawBehind {
            rect(color, borderColor, cornerRadius = cornerRadius, borderWidth = borderPx)
        }
    }

    //TODO should append to next layer or have a dedicated popups layer?
    inline fun popup(parentAnchors: Size = Size(0f, 1f), inheritConstraints: Boolean = true, crossinline block: () -> Unit) = layout.layer(1, inheritConstraints) {
        layout.node(Wrap, Wrap) {
            block()
            layout(0, 0)
            currentNode.parentAnchors = parentAnchors
        }
    }
    //TODO box implementation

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

    /**
     * An element which fills the remaining space after all other children have been sized in a row or column based on a weight.
     */
    fun spacer(width: Length = 0.dp, height: Length = 0.dp, weight: Float = 0f) = layout.node(width, height) {
        currentNode.weight = weight
        layout(0, 0)
    }

    inline fun directional(
        horizontal: Boolean,
        width: Length = Wrap,
        height: Length = Wrap,
        gap: Int = 0,
        align: Align = Align.START,
        crossinline content: () -> Unit,
    ) = layout.node(width, height) { // allocates element
        var maxSecondarySize = 0
        //TODO updating constraints for each child like compose does (needs a callback or no?)
        var totalWeight = 0f
        var used = 0
        val maxMainSize = if (horizontal) currentNode.constraints.maxWidth else currentNode.constraints.maxHeight
        content()
        forEachChild {
            used += if (horizontal) it.width else it.height
            maxSecondarySize = max(maxSecondarySize, if (horizontal) it.height else it.width)
            totalWeight += it.weight
        }
        used += (currentNode.childCount - 1).coerceAtLeast(0) * gap
        val leftover = if (totalWeight > 0) maxMainSize - used else 0

        // need to resolve actual width/height at this point (ex. we might choose to wrap children or fill max width, which can affect placement, ex. if placing evenly spaced items)
        if (horizontal) layout(used + leftover, maxSecondarySize)
        else layout(maxSecondarySize, used + leftover)
        // Align against our resolved cross size, which constraints may have grown past the largest child (ex. Fill)
        val crossSize = if (horizontal) currentNode.height else currentNode.width

        var currMain = 0
        forEachChild { child ->
            if (child.weight != 0f) {
                val size = ((child.weight / totalWeight) * leftover).toInt() //TODO rounding isn't pixel-perfect
                if (horizontal) child.width = size
                else child.height = size
            }
            // place children (their x,y coordinates are relative to the parent at this stage)
            val childMain = if (horizontal) child.width else child.height
            val childCross = if (horizontal) child.height else child.width
            if (horizontal) child.x = currMain else child.y = currMain
            currMain += childMain

            val offset = when (align) {
                Align.START -> 0
                Align.END -> crossSize - childCross
                Align.CENTER -> (crossSize - childCross) / 2
            }
            currMain += gap
            if (horizontal) child.y = offset else child.x = offset
        }
    }

    inline fun provideTextStyle(font: Font, block: () -> Unit) {
        val prev = this.font
        this.font = font
        block()
        this.font = prev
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

    inline fun button(
        crossinline onClick: () -> Unit,
        width: Length = Wrap,
        height: Length = Wrap,
        colors: ButtonColors = theme.primaryButton,
        crossinline content: () -> Unit,
    ) {
        val color = colors.containerColor
        surface(color, width, height, padding = 4) {
            val interaction = interactions.source()
            withContentColor(colors.contentColor) {
                content()
            }
            if (interaction.hovered) drawOver { rect(colors.contentColor.copy(a = 0.08), cornerRadius = 4f) }
            if (interaction.clicked) onClick()
        }
    }

    fun comboBox(
        options: List<String>,
        selected: Int,
        onSelected: (Int) -> Unit,
        width: Length = Wrap,
        height: Length = Wrap,
    ) {
        //TODO hovering should affect border color, but we currently have no way of passing interaction out here
        inputSurface {
            val interaction = interactions.source()
            row(align = Align.CENTER) {
                text(options[selected])
                spacer(weight = 1f)
                button(onClick = { interaction.focused = !interaction.focused }, colors = theme.iconButton) { text("${Lucide.ChevronDown}") }
            }
            if (interaction.clicked) interaction.focused = !interaction.focused
            if (interaction.focused) popup {
                column {
                    spacer(height = 4.dp)
                    //TODO popup should be able to know parent's measured width once we implement multiple passes
                    surface(theme.surfaceContainerLow, borderColor = theme.outlineVariant, borderPx = 1.5f, padding = 4) {
                        withContentColor(theme.onSurface) {
                            column(gap = 4) {
                                options.forEachIndexed { index, string ->
                                    val colors = if (index == selected) theme.primarySurfaceButton else theme.iconButton
                                    button(width = Fill, colors = colors, onClick = {
                                        onSelected(index)
                                        interaction.focused = false
                                    }) { text(string) }
                                }
                            }
                        }
                    }
                }
            }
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
        layout.layers.forEach { nodes ->
            nodes.forEachIndexed { n, node ->
                //TODO if node.clipEmpty, we can skip right to end since children will all be clipped,
                // draw previous node's post children if we're past its end (i.e. all its children have been drawn)
                while (drawPost.isNotEmpty() && nodes[drawPost.peek()].end <= n) {
                    val postNode = drawPost.pop()
                    drawList(nodes[postNode].drawPost, nodes[postNode])
                }

                // draw before our children
                drawList(node.drawPre, nodes[n])

                // Add our post draw to the stack if we have any
                if (node.drawPost != -1) {
                    drawPost.push(n)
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
                clip(node.clipX.toFloat(), node.clipY.toFloat(), node.clipRight.toFloat(), node.clipBottom.toFloat())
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