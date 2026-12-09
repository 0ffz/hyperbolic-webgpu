package me.dvyy.engine.ui.interaction

import androidx.collection.mutableLongLongMapOf
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import me.dvyy.engine.core.KeyboardEvents
import me.dvyy.engine.ui.layout.Layout
import me.dvyy.engine.ui.layout.NodeReference


class Interactions(val layout: Layout) {
    private val keyToNodeMap = mutableLongLongMapOf()
    private val nameToId = mutableLongLongMapOf()
    internal var clickedId: Long = -1
        private set
    internal var draggedId: Long = -1
        private set
    internal var hoveredId: Long = -1
        private set

    /** Node under the cursor on the frame the left button was let go, -1 otherwise. */
    internal var releasedId: Long = -1
        private set
    private var wasHeld = false
    internal var focusedId: Long = -1
    internal var localClickPosition: IntOffset = IntOffset(0, 0)
    var clickedNodeSize: IntSize = IntSize(0, 0)
        internal set

    /** Key presses and typed text from the last frame, read by the focused node through [Interaction.onKeyboardEvent]. */
    val keyboardEvents = KeyboardEvents()

    /** True while a node has keyboard focus, so key presses outside the GUI (e.g. shortcuts) should be ignored. */
    val wantsKeyboard: Boolean get() = focusedId != -1L

    /** True while the cursor is over a GUI node, so pointer input like scrolling shouldn't also reach the scene. */
    val wantsMouse: Boolean get() = hoveredId != -1L

    /** True unless a click this frame hit a GUI node (also true when there was no click). */
    val unhandledClick: Boolean get() = clickedId == -1L

    fun hashKey(key: String, seed: Long = 1): Long {
        var h = seed xor -0x340d631b7bdddcdbL          // FNV-1a 64-bit offset basis
        for (i in key.indices) {
            h = h xor key[i].code.toLong()
            h *= 0x100000001b3L                         // FNV prime
        }
        return h
    }

    fun reset() {
        keyToNodeMap.clear()
        // nameToId deliberately not cleared since we may depend on an id defined later in the UI (we read the previous frame's data so this is not an issue)
    }

    /** Get the next node's interaction. */
    fun peek(): Interaction {
        val cur = layout.currentNode
        val count = if (cur.layer == layout.layer) cur.childCount + 1 else cur.childCount
        //TODO move logic out to a function, this mix,mix needs to be exactly the same logic used for calculating the next node's id
        return Interaction(Layout.mix(Layout.mix(cur.interactionId, layout.layer.toLong()), count.toLong()))
    }

    fun get(named: String): Interaction {
        return Interaction(nameToId.getOrDefault(hashKey(named), Long.MIN_VALUE))
    }

    fun source(): Interaction {
        //TODO should be unique per layer
        val key = layout.currentNode.interactionId
        keyToNodeMap[key] = layout.currentNode.reference.bits
        return Interaction(key)
    }

    fun clearFocus() {
        focusedId = -1
    }
    fun source(named: String): Interaction {
        val source = source()
        nameToId[hashKey(named)] = source.id
        return source
    }

    //TODO we should really rework to a state machine where we're aware of click start pos/start node and click only goes through after letting go, drag only after some size
    fun updateState(
        /** Cursor position, null if not known yet (nothing is hovered then). */
        position: IntOffset?,
        clicked: Boolean,
        dragging: Boolean,
        keyboardEvents: KeyboardEvents,
    ) {
        var lastIndex = -1
        var lastLayer = 0
        var interactionId = -1L
        if (position != null) keyToNodeMap.forEachValue { bits ->
            val key = NodeReference(bits)
            val id = key.nodeId
            val layer = key.layer
            val node = layout.layers[layer][id]
            if ((lastLayer < layer || (lastLayer == layer && lastIndex < id)) && position.x - node.x in 0..<node.width && position.y - node.y in 0..<node.height) {
                lastIndex = id
                lastLayer = layer
                interactionId = node.interactionId
            }
        }
        this.keyboardEvents.setFrom(keyboardEvents)
        clickedId = if (clicked) interactionId else -1
        draggedId = if (dragging) interactionId else -1
        releasedId = if (wasHeld && !dragging) interactionId else -1
        wasHeld = dragging
        hoveredId = interactionId
        if (clicked && clickedId == -1L) focusedId = -1L
        if (position != null && lastIndex != -1/*(clicked && clickedId != -1L) || (dragging && draggedId != -1L)*/) {
            val node = layout.layers[lastLayer][lastIndex]
            localClickPosition = position - IntOffset(node.x, node.y)
            clickedNodeSize = IntSize(node.width, node.height)
        }
    }
}