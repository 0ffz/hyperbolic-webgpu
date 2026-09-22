package me.dvyy.engine.core

import korlibs.math.geom.SizeI
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import me.dvyy.engine.InputEvent
import me.dvyy.engine.InputState
import me.dvyy.engine.core.resources.*

@RenderGraphDSL
data class Scene(
    val gpuResources: GPUResourceManager,
    val graph: FrameGraph,
    override val resources: ResourceOwner = ResourceOwner(),
) : ResourceScope {
    internal val onUpdate = mutableListOf<FrameContext.() -> Unit>()
    //TODO multiple input declarations
    internal val onInput = mutableMapOf<InputEvent, InputState.() -> Unit>()

    fun onUpdate(block: FrameContext.() -> Unit) {
        onUpdate += block
    }

    fun input(block: InputContext.() -> Unit) {
        onInput.putAll(InputContext().apply(block).map)
    }

    private val job = Job(ApplicationScope.job)
    val coroutineScope: CoroutineScope = +CoroutineScope(job + AppDispatchers.Frontend).closing { it.cancel() }
}