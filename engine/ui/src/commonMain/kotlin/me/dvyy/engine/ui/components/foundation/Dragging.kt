package me.dvyy.engine.ui.components.foundation

import io.ygdrasil.webgpu.Color
import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.interaction.Interaction
import me.dvyy.engine.ui.theme.Colors

/**
 * Drag and drop state, one payload at a time (like ImGui's).
 *
 * A [dragSource] sets [payload] when it's pressed, it stays set while the left button is held, and on the frame the
 * button is released any hovered [dropTarget] that accepts its type receives it. [endFrame] then clears it.
 */
class DragDrop {
    /** What's currently being dragged, or null. */
    var payload: Any? = null
        private set

    /** Interaction id of the node the payload came from. */
    var sourceId: Long = -1
        private set

    val isDragging: Boolean get() = payload != null

    fun start(payload: Any, sourceId: Long) {
        this.payload = payload
        this.sourceId = sourceId
    }

    /** Called by [GUI.use] after the UI was declared: drop the payload once the button is up (targets had their chance). */
    @PublishedApi
    internal fun endFrame(leftHeld: Boolean) {
        if (!leftHeld) {
            payload = null
            sourceId = -1
        }
    }
}

/**
 * Makes the current node a drag source: pressing it starts dragging the value returned by [payload].
 * Call it inside the node, e.g. `surface { dragSource { item }; text(item.name) }`.
 *
 * @return true while this node's payload is being dragged, handy for dimming the source.
 */
inline fun GUI.dragSource(payload: () -> Any): Boolean {
    val source = interactions.source()
    if (source.clicked) {
        dragDrop.start(payload(), source.id)
    }
    return dragDrop.isDragging && dragDrop.sourceId == source.id
}

/**
 * Makes the current node a drop target for payloads of type [T]. While a [T] is dragged over it, an outline is drawn;
 * when the button is released over it, [onDrop] runs with the payload.
 *
 * Note hovering uses the topmost interaction source, so a target's child that's also a source (e.g. a button)
 * will block it while the cursor is over that child.
 */
inline fun <reified T : Any> GUI.dropTarget(
    outlineColor: Color = theme.primary,
    outlineWidth: Float = 2f,
    cornerRadius: Float = 4f,
    onDrop: (T) -> Unit,
): Interaction {
    val target = interactions.source()
    val payload = dragDrop.payload as? T ?: return target
    if (!target.hovered || dragDrop.sourceId == target.id) return target

    if (input.isLeftClick) drawOver {
        rect(Colors.transparent, borderColor = outlineColor, borderWidth = outlineWidth, cornerRadius = cornerRadius)
    } else onDrop(payload) // released this frame, payload is cleared at the end of it
    return target
}
