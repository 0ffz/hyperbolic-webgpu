package me.dvyy.engine.ui.layout

import androidx.collection.mutableIntListOf
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.constrain
import me.dvyy.engine.helpers.ReusableList
import kotlin.jvm.JvmInline
import kotlin.math.roundToInt

class Layout(
    val nodes: ReusableList<LayoutNode> = ReusableList(::LayoutNode),
) {
    var currentParent = -1
    var density: Float = 1f

    var contentConstraints = Constraints()

    //    var constraintsW = axisConstraints(0, 0)
//    var constraintsH = axisConstraints(0, 0)
    val node2DrawPrimitive = mutableIntListOf()

    context(node: NodeContext)
    val currentNode get() = nodes[node.index]

    inline fun use(width: Int, height: Int, block: Layout.() -> Unit) {
        nodes.clear()
        currentParent = -1
        contentConstraints = Constraints(0, width, 0, height)
        block()
        resolve()
    }

    @PublishedApi
    internal fun Constraints.calculate(width: Length, height: Length): Constraints {
        fun constrainAxis(length: Length, inMin: Int, inMax: Int): AxisConstraints {
            fun toPx(v: Int) = when {
                v == UNBOUNDED -> Int.MAX_VALUE
                length.isPx -> v
                else -> (v * density).roundToInt()
            }

            val lo = toPx(length.min)
            val hi = toPx(length.max)

            if (length.kind == FILL && inMax != Int.MAX_VALUE) {
                val v = inMax.coerceIn(lo, hi).coerceIn(inMin, inMax)
                return axisConstraints(v, v)
            }
            // RANGE, or FILL with no bound to fill: intersect with the incoming range
            val a = lo.coerceIn(inMin, inMax)
            val b = hi.coerceIn(a, inMax)
            return axisConstraints(a, b)
        }

        val w = constrainAxis(width, minWidth, maxWidth)
        val h = constrainAxis(height, minHeight, maxHeight)
        return Constraints(w.min, w.max, h.min, h.max)
    }

    context(self: NodeContext)
    fun layout(width: Int, height: Int) {
        val coerced = currentNode.constraints.constrain(IntSize(width, height))
        nodes[self.index].apply {
            end = nodes.size // at this point no more children are allowed to be emitted, so we know the last one
            this.width = coerced.width
            this.height = coerced.height
        }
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
        val constraints = contentConstraints.calculate(width, height)
        nodes.append {
            reset()
            this.constraints = constraints
            parent = currentParent
        }
        currentParent = index
        // Set child constraints to be at most the size of this node
        this@Layout.contentConstraints = Constraints(0, constraints.maxWidth, 0, constraints.maxHeight)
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
            contentConstraints = parent.constraints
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