package me.dvyy.engine.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import me.dvyy.engine.core.resources.*

@RenderGraphDSL
data class Scene(
    val engine: Engine,
    val gpuResources: GPUResourceManager,
    val graph: FrameGraph,
    override val resources: ResourceOwner = ResourceOwner(),
) : ResourceScope {
    internal val onUpdate = mutableListOf<FrameContext.() -> Unit>()

    //TODO multiple input declarations
    internal val onInput = mutableMapOf<InputEvent, InputState.() -> Unit>()
    internal var onKeyPress: (InputState.(KeyboardEvent) -> Unit)? = null

    fun onUpdate(block: FrameContext.() -> Unit) {
        onUpdate += block
    }

    fun input(block: InputContext.() -> Unit) {
        val context = InputContext().apply(block)
        onInput.putAll(context.map)
        context.keyPress?.let { onKeyPress = it }
    }

    private val job = Job(ApplicationScope.job)
    val coroutineScope: CoroutineScope = +CoroutineScope(job + AppDispatchers.Frontend).closing { it.cancel() }
}