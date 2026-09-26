package me.dvyy.engine.core.resources

import androidx.collection.MutableObjectList

/**
 * Class that tracks closeables, [close] will close each in reverse order they were added.
 *
 * In general, Kotlin [AutoCloseable]s should be idempotent, though this is not true for the WebGPU API wrappers,
 * closing multiple times can lead to native errors. Thus, a WebGPU closeable should be managed by *exactly one* resource owner.
 *
 * We provide [ResourceScope] to delegate to an owner more easily, as well as [resource] for a declarative definition,
 * and [unsafeResources] when the outer scope promises to manage resource closure itself.
 */
class ResourceOwner : AutoCloseable, ResourceScope {
    override val resources: ResourceOwner = this
    private val cleanupTasks = MutableObjectList<() -> Unit>()

    /**
     * Defers an explicit cleanup action to be executed when this stack is closed.
     */
    fun onClose(action: () -> Unit) {
        cleanupTasks.add(action)
    }

    fun addCloseable(closeable: AutoCloseable) {
        onClose { closeable.close() }
    }

    operator fun <T> plusAssign(resourceHolder: Resource<T>) {
        addCloseable(resourceHolder)
    }

    operator fun plusAssign(resourceHolder: AutoCloseable) {
        addCloseable(resourceHolder)
    }

    override fun close() {
        cleanupTasks.forEachReversed {
            runCatching { it.invoke() }
                .onFailure { err ->
                    println("Warning: Error during resource cleanup: ${err.message}")
                }
        }
        cleanupTasks.clear()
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