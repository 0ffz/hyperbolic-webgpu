package me.dvyy.engine.ui.interaction

import androidx.collection.mutableLongIntMapOf
import androidx.collection.mutableLongLongMapOf
import androidx.compose.ui.unit.IntOffset
import me.dvyy.engine.ui.layout.Layout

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
        return Interaction(Layout.mix(Layout.mix(cur.interactionId, layout.layer.toLong()), count.toLong()))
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