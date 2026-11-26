package me.dvyy.engine.ui.layout

import androidx.collection.mutableObjectListOf
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.constrain
import me.dvyy.engine.helpers.ReusableList

class Layout : DensityContext {
    override var density: Float = 1f
    val layers = mutableObjectListOf(ReusableList(::LayoutNode))
    var layer = 0
    var nodes: ReusableList<LayoutNode> = layers[0]
    var currentNode: LayoutNode = RootNode
    var currentAnchor: LayoutNode = RootNode
    var viewportConstraints = Constraints()
    var contentConstraints = Constraints()

    inline fun use(width: Int, height: Int, crossinline block: Layout.() -> Unit) {
        reset(Constraints(0, width, 0, height))
        layer(0, inheritConstraints = false) {
            block()
        }
        resolve()
    }

    inline fun layer(id: Int, inheritConstraints: Boolean, crossinline block: () -> Unit) {
        ensureLayerCapacity(id)
        val currLayer = nodes
        val prevLayer = layer
        layer = id
        nodes = layers[id]
        val prevConstraints = contentConstraints
        val prevNode = currentNode
        if (!inheritConstraints) contentConstraints = viewportConstraints
        currentAnchor = prevNode
//        currentNode = RootNode
        block()
        nodes = currLayer
//        currentNode = prevNode
        if (!inheritConstraints) contentConstraints = prevConstraints
        layer = prevLayer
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

    //TODO crossinline?
    inline fun node(width: Length, height: Length, block: context(LayoutNode) Layout.() -> Unit) {
        val self = open(width, height)
        block(self, this)
        close(self)
    }

    @PublishedApi
    internal fun open(width: Length, height: Length): LayoutNode {
        val constraints = contentConstraints.constrain(width, height)
        // Update info on parent, only if on the same layer
        if (currentNode.index != -1 && currentNode.layer == layer) {
            currentNode.childCount++
        }
        val node = nodes.append {
            reset()
            index = nodes.lastIndex
            this.constraints = constraints
            this.layer = this@Layout.layer
            parent = currentNode //TODO can we just set the node directly?
            interactionId = mix(mix(currentNode.interactionId, layer.toLong()), currentNode.childCount.toLong())
        }
        currentNode = node
        // Set child constraints to be at most the size of this node
        this@Layout.contentConstraints = Constraints(0, constraints.maxWidth, 0, constraints.maxHeight)
        return node
    }

    @PublishedApi
    internal fun close(node: LayoutNode) {
        val parent = node.parent
        node.end = nodes.size
        // set constraints back to parent's
        if (parent !== RootNode) {
            currentNode = parent //step back up so next items get correct parent
            val parent = parent
            if (parent.layer == node.layer) {
                parent.end = node.end // update end as we go so forEachChild works while not all children have been emitted
                parent.onChildClosed.next(node.width, node.height)
                contentConstraints = Constraints(0, parent.constraints.maxWidth, 0, parent.constraints.maxHeight)
            }
        } else {
            currentNode = RootNode
            contentConstraints = Constraints(0, viewportConstraints.maxWidth, 0, viewportConstraints.maxHeight)
        }
    }


    @PublishedApi
    internal fun reset(constraints: Constraints) {
        layers.forEach { it.clear() }
        RootNode.apply { // reset in case anything updated root node
            reset()
            interactionId = mix(-1, 0)
        }
        viewportConstraints = constraints
        currentNode = RootNode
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
        layers.forEach { nodes ->
            nodes.forEach { node ->
                // Clip child nodes to parent bounds
                val p = node.parent
                if (p === RootNode || p.layer != node.layer) {
                    node.clip(0, 0, viewportConstraints.maxWidth, viewportConstraints.maxHeight)
                } else {
                    node.copyClip(p)
                    if (p.clipsChildren) node.intersectClip(p.x, p.y, p.width, p.height)
                }
                // Convert relative to absolute positions
                if (p !== RootNode) {
                    node.x += p.x + ((node.parentAnchors.width * p.width) + node.width * node.parentOffset.width).toInt()
                    node.y += p.y + ((node.parentAnchors.height * p.height) + node.height * node.parentOffset.height).toInt()
                }
            }
        }
    }

    @PublishedApi
    internal fun ensureLayerCapacity(size: Int) {
        while (layers.size <= size) {
            layers.add(ReusableList(::LayoutNode))
        }
    }

    companion object {
        val EmptyOnChildClosed = OnChildClosed { _, _ -> }
        val RootNode = LayoutNode()

        fun mix(parent: Long, value: Long): Long {
            var h = parent xor (value * -0x61c8864680b583ebL)
            h = (h xor (h ushr 33)) * -0xae502812aa7333L
            return h xor (h ushr 33)
        }
    }
}

fun interface OnChildClosed {
    fun next(childW: Int, childH: Int)
}