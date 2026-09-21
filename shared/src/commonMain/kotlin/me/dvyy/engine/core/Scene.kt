package me.dvyy.engine.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import me.dvyy.engine.core.resources.GPUResourceManager
import me.dvyy.engine.core.resources.ResourceOwner
import me.dvyy.engine.core.resources.ResourceScope
import me.dvyy.engine.core.resources.closing
import me.dvyy.engine.core.resources.unaryPlus

@RenderGraphDSL
data class Scene(
    val gpuResources: GPUResourceManager,
    val graph: FrameGraph,
    override val resources: ResourceOwner = ResourceOwner(),
) : ResourceScope {
    internal val onUpdate = mutableListOf<FrameContext.() -> Unit>()
    internal val onInput = mutableListOf<() -> Unit>()

    fun onUpdate(block: FrameContext.() -> Unit) {
        onUpdate += block
    }

    fun input(block: InputContext.() -> Unit) {

    }

    private val job = Job(ApplicationScope.job)
    val coroutineScope: CoroutineScope = +CoroutineScope(job + AppDispatchers.Frontend).closing { it.cancel() }
}