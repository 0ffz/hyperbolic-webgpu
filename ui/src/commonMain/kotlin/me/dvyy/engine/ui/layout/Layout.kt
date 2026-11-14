package me.dvyy.engine.ui.layout

import androidx.collection.mutableIntListOf
import me.dvyy.engine.helpers.ReusableList
import kotlin.jvm.JvmInline
import kotlin.math.roundToInt

class Layout(
    val nodes: ReusableList<LayoutNode> = ReusableList(::LayoutNode),
) {
    var currentParent = -1
    var density: Float = 1f

    var constraintsW = axisConstraints(0, 0)
    var constraintsH = axisConstraints(0, 0)
    val node2DrawPrimitive = mutableIntListOf()

    context(node: NodeContext)
    val currentNode get() = nodes[node.index]

    inline fun use(width: Int, height: Int, block: Layout.() -> Unit) {
        nodes.clear()
        currentParent = -1
        this@Layout.constraintsW = axisConstraints(0, width)
        this@Layout.constraintsH = axisConstraints(0, height)
        block()
        resolve()
    }

    @PublishedApi
    internal fun Length.reduce(constraints: AxisConstraints): AxisConstraints {
        val inMin = constraints.min
        val inMax = constraints.max

        fun toPx(v: Int) = when {
            v == UNBOUNDED -> Int.MAX_VALUE
            isPx -> v
            else -> (v * density).roundToInt()
        }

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
    inline fun layout(width: Int, height: Int, block: (width: Int, height: Int) -> Unit) {
        val cW = currentNode.constraintsW.coerce(width)
        val cH = currentNode.constraintsH.coerce(height)
        nodes[self.index].apply {
            end = nodes.size // at this point no more children are allowed to be emitted, so we know the last one
            this.width = cW
            this.height = cH
        }
        block(cW, cH)
    }

    context(self: NodeContext)
    inline fun forEachChild(block: (LayoutNode) -> Unit) {
        val index = self.index
        var childI = index + 1
        val stop = nodes[index].end
        while (childI < stop) {
            val child = nodes[childI]
            block(child)
            childI = child.end
        }
    }

    inline fun node(width: Length, height: Length, block: context(NodeContext) Layout.() -> Unit) {
        val self = open(width, height)
        block(NodeContext(self), this)
        close(self)
    }

    @PublishedApi
    internal fun open(width: Length, height: Length): Int {
        val index = nodes.size
        val w = width.reduce(this@Layout.constraintsW)
        val h = height.reduce(this@Layout.constraintsH)
        nodes.append {
            reset()
            this.constraintsW = w
            this.constraintsH = h
            parent = currentParent
        }
        currentParent = index
        // Set child constraints to be at most the size of this node
        this@Layout.constraintsW = axisConstraints(0, w.max)
        this@Layout.constraintsH = axisConstraints(0, h.max)
        return index
    }

    @PublishedApi
    internal fun close(index: Int) {
        val data = nodes[index]
        data.end = nodes.size
        currentParent = data.parent //step back up so next items get correct parent
        // set constraints back to parent's
        if (data.parent != -1) {
            val parent = nodes[data.parent]
            parent.onChildClosed.next(data.width, data.height)
            constraintsW = parent.constraintsW
            constraintsH = parent.constraintsH
        }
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
        nodes.forEach {
            if (it.parent != -1) {
                val parent = nodes[it.parent]
                it.x += parent.x
                it.y += parent.y
            }
        }
    }

    companion object {
        val EmptyOnChildClosed = OnChildClosed { _, _ -> }
    }
}

fun interface OnChildClosed {
    fun next(childW: Int, childH: Int)
}

@JvmInline
value class NodeContext(val index: Int)