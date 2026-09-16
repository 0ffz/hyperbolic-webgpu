package me.dvyy.engine.core.resources

/**
 * A resource management container that executes registered teardown actions in LIFO order.
 */
class ResourceHolder : AutoCloseable, UsesResources {
    override val resources: ResourceHolder = this
    private val cleanupTasks = mutableListOf<() -> Unit>()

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
        for (i in cleanupTasks.indices.reversed()) {
            runCatching { cleanupTasks[i].invoke() }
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
fun <T: AutoCloseable> T.asResource() = closing { it.close() }

inline fun <T> T.closing(crossinline onClose: (T) -> Unit) = object : Resource<T> {
    override val resource: T = this@closing
    override fun close() {
        onClose(this@closing)
    }
}
inline fun <T> resource(crossinline create: context(UsesResources) () -> T) = resource(create, {})

inline fun <T> resource(crossinline create: context(UsesResources) () -> T, crossinline onClose: (T) -> Unit): Resource<T> = object : Resource<T>, UsesResources {
    override val resources: ResourceHolder = ResourceHolder()
    override val resource: T = create()

    override fun close() {
        resources.close()
        onClose(resource)
    }
}

context(resources: UsesResources)
operator fun <T> Resource<T>.unaryPlus(): T {
    resources.resources.addCloseable(this)
    return this.resource
}
context(resources: UsesResources)
operator fun <T: AutoCloseable> T.unaryPlus(): T {
    resources.resources.addCloseable(this)
    return this
}

interface UsesResources {
    val resources: ResourceHolder
}