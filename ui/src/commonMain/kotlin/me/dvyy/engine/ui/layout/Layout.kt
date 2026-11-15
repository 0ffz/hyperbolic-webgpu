package me.dvyy.engine.ui.layout

import androidx.collection.mutableIntListOf
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.constrain
import me.dvyy.engine.helpers.ReusableList
import kotlin.math.roundToInt

class Layout(
    val nodes: ReusableList<LayoutNode> = ReusableList(::LayoutNode),
) {
    val noNode = LayoutNode().apply {
        interactionId = mix(-1, 0)
    }
    var currentNode: LayoutNode = noNode // avoid null boxing
    var density: Float = 1f

    var contentConstraints = Constraints()

    //    var constraintsW = axisConstraints(0, 0)
//    var constraintsH = axisConstraints(0, 0)
    val node2DrawPrimitive = mutableIntListOf()


    inline fun use(width: Int, height: Int, block: Layout.() -> Unit) {
        nodes.clear()
        currentNode = noNode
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

    context(self: LayoutNode)
    fun layout(width: Int, height: Int) {
        val coerced = currentNode.constraints.constrain(IntSize(width, height))
        nodes[self.index].apply {
            this.width = coerced.width
            this.height = coerced.height
        }
    }


    context(self: LayoutNode)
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

    inline fun node(width: Length, height: Length, block: context(LayoutNode) Layout.() -> Unit) {
        val self = open(width, height)
        block(self, this)
        close(self)
    }

    fun mix(parent: Long, value: Long): Long {
        var h = parent xor (value * -0x61c8864680b583ebL)
        h = (h xor (h ushr 33)) * -0xae502812aa7333L
        return h xor (h ushr 33)
    }

    @PublishedApi
    internal fun open(width: Length, height: Length): LayoutNode {
        val constraints = contentConstraints.calculate(width, height)
        // Update info on parent
        if (currentNode.index != -1) {
            currentNode.childCount++
        }
        val node = nodes.append {
            reset()
            index = nodes.lastIndex
            this.constraints = constraints
            parent = currentNode.index //TODO can we just set the node directly?
            interactionId = mix(currentNode.interactionId, currentNode.childCount.toLong())
        }
        currentNode = node
        // Set child constraints to be at most the size of this node
        this@Layout.contentConstraints = Constraints(0, constraints.maxWidth, 0, constraints.maxHeight)
        return node
    }

    @PublishedApi
    internal fun close(node: LayoutNode) {
        node.end = nodes.size
        // set constraints back to parent's
        if (node.parent != -1) {
            currentNode = nodes[node.parent] //step back up so next items get correct parent
            val parent = nodes[node.parent]
            parent.end = node.end // update end as we go so forEachChild works while not all children have been emitted
            parent.onChildClosed.next(node.width, node.height)
            contentConstraints = Constraints(0, parent.constraints.maxWidth, 0,parent.constraints.maxHeight)
        } else {
            currentNode = noNode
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