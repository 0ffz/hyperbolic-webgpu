package me.dvyy.engine.core.resources

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async

/**
 * A value that is loaded asynchronously, tied to the lifetime of the [ResourceOwner] that created it.
 *
 * Frame code should use [getOrNull] and skip work until the asset is ready, load code can [await] it.
 */
class Asset<T> internal constructor(private val deferred: Deferred<T>) {
    /** True once loading completed successfully. */
    val isReady: Boolean get() = deferred.isCompleted && !deferred.isCancelled

    @OptIn(ExperimentalCoroutinesApi::class)
    fun getOrNull(): T? = if (isReady) deferred.getCompleted() else null

    suspend fun await(): T = deferred.await()
}

/**
 * Loads a value asynchronously on [dispatcher], cancelled if the calling scope's owner is closed.
 *
 * [block] runs with its own child [ResourceOwner], so anything registered via `+` belongs to this load and
 * is closed along with the parent, or immediately if the load fails or is cancelled partway.
 *
 * To touch the GPU, switch to the engine loop with `withContext(AppDispatchers.Sync) { ... }`.
 */
context(scope: ResourceScope)
fun <T> load(
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
    block: suspend context(ResourceScope) () -> T,
): Asset<T> {
    val owner = scope.resources
    val child = ResourceOwner()
    owner += child
    return Asset(owner.async(dispatcher) {
        try {
            with(child) { block() }
        } catch (e: Throwable) {
            if (e !is CancellationException) println("Warning: Failed to load asset: ${e.message}")
            child.close()
            throw e
        }
    })
}
