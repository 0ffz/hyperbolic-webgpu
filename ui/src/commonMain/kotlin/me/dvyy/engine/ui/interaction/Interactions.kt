package me.dvyy.engine.ui.interaction

import androidx.collection.MutableObjectList
import androidx.collection.ObjectList
import androidx.collection.mutableLongLongMapOf
import androidx.compose.ui.unit.IntOffset
import me.dvyy.engine.core.KeyPress
import me.dvyy.engine.ui.layout.Layout
import me.dvyy.engine.ui.layout.NodeReference


class Interactions(val layout: Layout) {
    private val keyToNodeMap = mutableLongLongMapOf()
    private val nameToId = mutableLongLongMapOf()
    internal var clickedId: Long = -1
        private set
    internal var hoveredId: Long = -1
        private set
    internal var typed: String? = null
        private set
    internal var focusedId: Long = -1

    /** Key presses from the last frame, read by the focused node through [Interaction.onKeyPress]. */
    val keyPresses: ObjectList<KeyPress>
        field = MutableObjectList<KeyPress>()

    /** True while a node has keyboard focus, so key presses outside the GUI (e.g. shortcuts) should be ignored. */
    val wantsKeyboard: Boolean get() = focusedId != -1L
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
        keyPresses: ObjectList<KeyPress>,
    ) {
        var lastIndex = -1
        var lastLayer = 0
        var interactionId = -1L
        val (x, y) = position
        keyToNodeMap.forEachValue { bits ->
            val key = NodeReference(bits)
            val id = key.nodeId
            val layer = key.layer
            val node = layout.layers[layer][id]
            if ((lastLayer < layer || (lastLayer == layer && lastIndex < id)) && x - node.x in 0..<node.width && y - node.y in 0..<node.height) {
                lastIndex = id
                lastLayer = layer
                interactionId = node.interactionId
            }
        }
        this.typed = typed.toString()
        this.keyPresses.clear()
        this.keyPresses.addAll(keyPresses)
        clickedId = if (clicked) interactionId else -1
        hoveredId = interactionId
        if (clicked && clickedId == -1L) focusedId = -1L
        prevFocused = focusedId
    }
}