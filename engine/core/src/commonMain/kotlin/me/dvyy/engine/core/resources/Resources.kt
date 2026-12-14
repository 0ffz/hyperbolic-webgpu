package me.dvyy.engine.core.resources

import androidx.collection.MutableObjectList
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import me.dvyy.engine.core.AppDispatchers
import kotlin.coroutines.CoroutineContext

/**
 * Class that tracks closeables, [close] will close each in reverse order they were added.
 *
 * In general, Kotlin [AutoCloseable]s should be idempotent, though this is not true for the WebGPU API wrappers,
 * closing multiple times can lead to native errors. Thus, a WebGPU closeable should be managed by *exactly one* resource owner.
 *
 * An owner can be reused (ex. for per-frame resources) via [release], which closes everything added so far but keeps the owner open.
 * [close] is terminal: it also cancels coroutines launched in this scope, and anything added afterwards is closed immediately.
 *
 * We provide [ResourceScope] to delegate to an owner more easily, as well as [resource] for a declarative definition,
 * and [unsafeResources] when the outer scope promises to manage resource closure itself.
 */
class ResourceOwner : AutoCloseable, ResourceScope, CoroutineScope {
    override val resources: ResourceOwner = this
    private val lock = SynchronizedObject()
    private var closed = false

    // Double buffered so release() doesn't allocate
    private var cleanupTasks = MutableObjectList<AutoCloseable>()
    private var releasing = MutableObjectList<AutoCloseable>()

    // Created lazily, most owners never launch coroutines
    private var job: Job? = null

    /** Coroutines launched here are cancelled when this owner is closed. */
    override val coroutineContext: CoroutineContext
        get() = synchronized(lock) {
            job ?: SupervisorJob().also {
                if (closed) it.cancel()
                job = it
            }
        } + AppDispatchers.Frontend

    /**
     * Defers an explicit cleanup action to be executed when this stack is closed.
     * If this owner is already closed (ex. an async load finished late), [action] runs immediately.
     */
    fun onClose(action: () -> Unit) {
        addCloseable(AutoCloseable(action))
    }

    fun addCloseable(closeable: AutoCloseable) {
        val runNow = synchronized(lock) {
            if (!closed) cleanupTasks.add(closeable)
            closed
        }
        if (runNow) runCleanup(closeable)
    }

    operator fun <T> plusAssign(resourceHolder: Resource<T>) {
        addCloseable(resourceHolder)
    }

    operator fun plusAssign(resourceHolder: AutoCloseable) {
        addCloseable(resourceHolder)
    }

    /**
     * Closes everything added so far in reverse order, but keeps this owner usable.
     * Coroutines are not cancelled.
     */
    fun release() {
        val tasks = synchronized(lock) {
            val tasks = cleanupTasks
            cleanupTasks = releasing
            releasing = tasks
            tasks
        }
        tasks.forEachReversed { runCleanup(it) }
        tasks.clear()
    }

    override fun close() {
        val job = synchronized(lock) {
            if (closed) return
            closed = true
            job
        }
        job?.cancel()
        release()
    }

    private fun runCleanup(closeable: AutoCloseable) {
        runCatching { closeable.close() }
            .onFailure { err ->
                println("Warning: Error during resource cleanup: ${err.message}")
            }
    }
}

interface Resource<T> : AutoCloseable {
    val resource: T
}

fun <T : AutoCloseable> T.asResource() = closing { it.close() }

inline fun <T> T.closing(crossinline onClose: (T) -> Unit) = object : Resource<T> {
    override val resource: T = this@closing
    override fun close() {
        onClose(this@closing)
    }
}

inline fun <T> resource(crossinline create: context(ResourceScope) () -> T): Resource<T> = resource(create, {})

/**
 * Allows consuming resources without automatically binding to any context.
 * The owning scope must manage cleaning up these resources itself, mainly useful when caching.
 */
inline fun <T> unsafeResources(crossinline create: context(ResourceScope) () -> T): T {
    val context = ResourceOwner()
    return with(context) { create() }
}

inline fun <T> resource(crossinline create: context(ResourceScope) () -> T, crossinline onClose: (T) -> Unit): Resource<T> = object : Resource<T>, ResourceScope {
    override val resources: ResourceOwner = ResourceOwner()
    override val resource: T = create()

    override fun close() {
        resources.close()
        onClose(resource)
    }
}

context(resources: ResourceScope)
operator fun <T> Resource<T>.unaryPlus(): T {
    resources.resources.addCloseable(this)
    return this.resource
}

context(resources: ResourceScope)
operator fun <T : AutoCloseable> T.unaryPlus(): T {
    resources.resources.addCloseable(this)
    return this
}

interface ResourceScope {
    val resources: ResourceOwner
}