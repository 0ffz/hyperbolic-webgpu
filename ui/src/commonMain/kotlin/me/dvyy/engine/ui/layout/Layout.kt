package me.dvyy.engine.ui.layout

import androidx.collection.mutableIntListOf
import androidx.compose.ui.unit.IntSize
import io.ygdrasil.webgpu.Color
import me.dvyy.engine.buffers.StorageBuffer
import me.dvyy.engine.helpers.IntStack
import me.dvyy.engine.helpers.ReusableList
import me.dvyy.engine.structs.invoke
import me.dvyy.engine.ui.Colors
import me.dvyy.generated.shaders.*
import kotlin.jvm.JvmInline
import kotlin.math.max
import kotlin.math.roundToInt

class UI(
    val gpuDrawBuffer: StorageBuffer<UiQuad>,
    val layout: ReusableList<LayoutNode> = ReusableList(::LayoutNode),
    val drawCommands: ReusableList<DrawCommand> = ReusableList(::DrawCommand),
) {
    var currentParent = -1
    var density: Float = 1f

    var widthConstraints = axisConstraints(0, 0)
    var heightConstraints = axisConstraints(0, 0)
    val node2DrawPrimitive = mutableIntListOf()

    @PublishedApi
    internal var onChildClosed: OnChildClosed = OnChildClosed { _, _ -> }


    inline fun use(width: Int, height: Int, block: UI.() -> Unit) {
        layout.clear()
        drawCommands.clear()
        gpuDrawBuffer.clear()
        widthConstraints = axisConstraints(0, width)
        heightConstraints = axisConstraints(0, height)
        block()
        resolve()
    }

    inline fun childContent(onChildClosed: OnChildClosed, content: () -> Unit) {
        val prevWC = widthConstraints
        val prevHC = heightConstraints
        val previous = this.onChildClosed
        this.onChildClosed = onChildClosed
        // Children don't get the parent's minimum constraints, only max
        widthConstraints = axisConstraints(0, prevWC.max)
        heightConstraints = axisConstraints(0, prevHC.max)
        try {
            content()
        } finally {
            // Return parent's properties
            widthConstraints = prevWC
            heightConstraints = prevHC
            this.onChildClosed = previous
        }
    }

    @PublishedApi
    internal fun Length.reduce(constraints: AxisConstraints): AxisConstraints {
        val inMin = constraints.min
        val inMax = constraints.max

        fun toPx(v: Int) = if (v == UNBOUNDED) Int.MAX_VALUE
        else if (isPx) v else (v * density).roundToInt()

        val lo = toPx(min)
        val hi = toPx(max)

        if (kind == FILL && inMax != Int.MAX_VALUE) {
            val v = inMax.coerceIn(lo, hi).coerceIn(inMin, inMax)
            return axisConstraints(v, v)
        }
        // RANGE, or FILL with no bound to fill: intersect with the incoming range
        val a = lo.coerceIn(inMin, inMax)
        val b = hi.coerceIn(a, inMax)
        return axisConstraints(a, b)
    }

    context(self: NodeContext)
    fun drawRect(behind: Boolean, x: Float, y: Float, width: Float, height: Float, color: Color) = layout[self.index].apply {
        val index = drawCommands.size
        // Set pointer to beginning of linked list if it's not already set
        if (behind && drawPre == -1) drawPre = index else if (!behind && drawPost == -1) drawPost = index

        // Update previous last reference to point to new
        val prev = if (behind) drawPreTail else drawPostTail
        if (prev != -1) drawCommands[prev].next = index

        // Update last reference
        if (behind) drawPreTail = index else drawPostTail = index
        drawCommands.append().apply {
            reset()
            this.color = color
            rect(x, y, width, height)
            next = -1
        }
    }

    fun rect(width: Length, height: Length, color: Color = Colors.primary) = node(width, height) {
        layout(0, 0) { width, height ->  // 0 => Always take minimum of constraints when a range is provided
            drawRect(behind = true, 0f, 0f, width.toFloat(), height.toFloat(), color)
        }
    }

    inline fun column(width: Length = Wrap, height: Length = Wrap, content: () -> Unit) = node(width, height) { // allocates element
        var maxWidth = 0
        var height = 0
        childContent(OnChildClosed { w, h ->
            height += h
            maxWidth = max(maxWidth, w)
            // TODO update remaining constraints
        }, content)
        var currHeight = 0
        // need to resolve actual width/height at this point (ex. we might choose to wrap children or fill max width, which can affect placement, ex. if placing evenly spaced items)
        layout(maxWidth, height) { width, height -> //TODO should pass back coerced width/height here
            forEachChild {
                // place children (their x,y coordinates are relative to the parent at this stage)
                val child = layout[it]
                child.y = currHeight
                currHeight += child.height
            }
        }
        //TODO draw here
    } // calculates constraints for next element, sets width and height


    context(self: NodeContext)
    inline fun layout(width: Int, height: Int, block: (width: Int, height: Int) -> Unit) {
        val cW = widthConstraints.coerce(width)
        val cH = heightConstraints.coerce(height)
        layout[self.index].apply {
            end = layout.size // at this point no more children are allowed to be emitted, so we know the last one
            this.width = cW
            this.height = cH
        }
        block(cW, cH)
    }

    context(self: NodeContext)
    inline fun forEachChild(block: (Int) -> Unit) {
        val index = self.index
        var child = index + 1
        val stop = layout[index].end
        while (child < stop) {
            block(child)
            child = layout[child].end
        }
    }

    inline fun node(width: Length, height: Length, block: context(NodeContext) () -> Unit) {
        val self = open()
        val prevW = widthConstraints
        val prevH = heightConstraints
        widthConstraints = width.reduce(widthConstraints)
        heightConstraints = height.reduce(heightConstraints)
        try {
            block(NodeContext(self))
        } finally {
            widthConstraints = prevW
            heightConstraints = prevH
            close(self)
        }
    }

    @PublishedApi
    internal fun open(): Int {
        val index = layout.size
        layout.append().apply {
            reset()
            parent = currentParent
        }
        currentParent = index
        return index
    }

    @PublishedApi
    internal fun close(index: Int) {
        val data = layout[index]
        data.end = layout.size
        currentParent = data.parent //step back up so next items get correct parent
        onChildClosed.next(data.width, data.height)
    }

    /**
     * Converts relative positions to absolute ones.
     *
     * Parent nodes are always emitted before children,
     * so passing left to right a child always knows the absolute position of its parent
     * and thus can calculate its own absolute position as a local offset + parent position.
     */
    @PublishedApi
    internal fun resolve() {
        // Convert relative to absolute positions
        layout.forEach {
            if (it.parent != -1) {
                val parent = layout[it.parent]
                it.x += parent.x
                it.y += parent.y
            }
        }
        // Convert draw commands to absolute positions and materialize them
        // Walk the linked lists for drawing behind and in front, for front draws we add the current node id to a stack
        // This is also where objects that are fully clipped get ignored
        val drawPost = IntStack() //TODO move out to avoid alloc, helper data structure
        layout.forEachIndexed { n, node ->
            // draw previous node's post children if we're past its end (i.e. all its children have been drawn)
            while (drawPost.isNotEmpty() && layout[drawPost.peek()].end <= n) {
                val postNode = drawPost.pop()
                drawList(layout[postNode].drawPost, postNode)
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
            drawList(layout[nodeId].drawPost, nodeId)
        }

    }

    private fun drawList(commandHead: Int, node: Int) {
        var index = commandHead
        while (index != -1) {
            val drawCommand = drawCommands[index]
            val layoutNode = layout[node]

            gpuDrawBuffer.append {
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

fun interface OnChildClosed {
    fun next(childW: Int, childH: Int)
}

@JvmInline
value class NodeContext(val index: Int)