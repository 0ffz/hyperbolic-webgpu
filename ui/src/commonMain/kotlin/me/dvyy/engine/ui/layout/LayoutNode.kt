package me.dvyy.engine.ui.layout

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import kotlin.math.max
import kotlin.math.min

/**
 * A node in the layout tree, stored in depth-first order in a reusable list.
 * Nodes refer to each other and to draw commands by index, never by reference, since objects get reused between frames.
 */
class LayoutNode {
    val reference get() = NodeReference(layer, index)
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
    var parentOffset = Size(0f, 0f)
    var clipX = 0
    var clipY = 0
    var clipW = 0
    var clipH = 0
    val clipRight get() = clipX + clipW
    val clipBottom get() = clipY + clipH

    var clipsChildren = false
    val clipEmpty get() = clipW == 0 || clipH == 0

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

    /** Clip to a rect given as position and size (same as [clip], named to pair with the helpers below). */
    fun clip(x: Int, y: Int, width: Int, height: Int) {
        this.clipX = x
        this.clipY = y
        this.clipW = width
        this.clipH = height
    }


    /** Inherit [other]'s clip unchanged (for a parent that doesn't clip its children). */
    fun copyClip(other: LayoutNode) {
        clipX = other.clipX
        clipY = other.clipY
        clipW = other.clipW
        clipH = other.clipH
    }

    /** Shrink the clip to its overlap with the given rect. With no overlap, the size becomes 0 (nothing visible). */
    fun intersectClip(x: Int, y: Int, width: Int, height: Int) {
        val x0 = max(clipX, x)
        val y0 = max(clipY, y)
        val x1 = min(clipX + clipW, x + width)
        val y1 = min(clipY + clipH, y + height)
        clip(x0, y0, (x1 - x0).coerceAtLeast(0), (y1 - y0).coerceAtLeast(0))
    }


    /** True if part of this node's rect lies inside its clip (edges touching doesn't count). */
    val isVisible: Boolean
        get() = width > 0 && height > 0 && clipW > 0 && clipH > 0 &&
                x < clipX + clipW && clipX < x + width &&
                y < clipY + clipH && clipY < y + height

    /** For hit testing: the point is inside both the node's rect and its clip. */
    fun visibleAt(px: Int, py: Int): Boolean =
        px - x in 0..<width && py - y in 0..<height &&
                px - clipX in 0..<clipW && py - clipY in 0..<clipH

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
        parentOffset = Size(0f, 0f)
        layer = -1
        end = -1
        drawPre = -1
        drawPreTail = -1
        drawPost = -1
        drawPostTail = -1
        clipX = 0
        clipY = 0
        clipW = 0
        clipH = 0
        clipsChildren = false
    }
}
