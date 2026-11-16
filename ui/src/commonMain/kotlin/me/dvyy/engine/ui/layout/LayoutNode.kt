package me.dvyy.engine.ui.layout

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Constraints

/**
 * A node in the layout tree, stored in depth-first order in a reusable list.
 * Nodes refer to each other and to draw commands by index, never by reference, since objects get reused between frames.
 */
class LayoutNode {
    var index = -1
    /** Position, relative to the parent until resolved, then absolute. */
    var x = 0
    var y = 0
    var width = 0
    var height = 0
    var weight = 0f
    var constraints = Constraints()
    var onChildClosed: OnChildClosed = Layout.EmptyOnChildClosed
    var childCount = 0
    var interactionId = -1L
    /** Index of the parent node, -1 for a root. */
    var parent: LayoutNode = Layout.RootNode
    var layer: Int = -1
    var parentAnchors = Size(0f, 0f)

    /** One past the index of this node's last descendant, i.e. the index of the next sibling (-1 while open). */
    var end = -1

    /** First/last draw command drawn BEFORE children, -1 if none. */
    var drawPre = -1
    var drawPreTail = -1

    /** First/last draw command drawn AFTER children, -1 if none. */
    var drawPost = -1
    var drawPostTail = -1

    fun rect(x: Int, y: Int, width: Int, height: Int) {
        this.x = x
        this.y = y
        this.width = width
        this.height = height
    }

    /** Resets every field to its default, call this when getting a node from a reusable list. */
    fun reset() {
        index = -1
        x = 0
        y = 0
        width = 0
        height = 0
        weight = 0f
        constraints = Constraints()
        onChildClosed = Layout.EmptyOnChildClosed
        childCount = 0
        interactionId = -1
        parent = Layout.RootNode
        parentAnchors = Size(0f, 0f)
        layer = -1
        end = -1
        drawPre = -1
        drawPreTail = -1
        drawPost = -1
        drawPostTail = -1
    }
}
