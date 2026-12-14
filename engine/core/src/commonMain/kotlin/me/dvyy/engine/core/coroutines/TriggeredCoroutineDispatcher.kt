package me.dvyy.engine.core.coroutines

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlin.coroutines.CoroutineContext

class ConcurrentBuffer<T> {
    @PublishedApi
    internal val inputBuffer = mutableListOf<T>()

    @PublishedApi
    internal val outputBuffer = mutableListOf<T>()

    @PublishedApi
    internal val lock = SynchronizedObject()

    fun isEmpty(): Boolean = inputBuffer.isEmpty()
    fun isNotEmpty(): Boolean = inputBuffer.isNotEmpty()

    inline fun consumeAll(block: (List<T>) -> Unit) {
        synchronized(lock) {
            outputBuffer.addAll(inputBuffer)
            inputBuffer.clear()
        }
        block(outputBuffer)
        outputBuffer.clear()
    }

    fun add(element: T) {
        synchronized(lock) {
            inputBuffer.add(element)
        }
    }
}

class TriggeredCoroutineDispatcher(val name: String) : CoroutineDispatcher() {
    private val taskQueue = ConcurrentBuffer<Runnable>()

    override fun dispatch(context: CoroutineContext, block: Runnable) {
        taskQueue.add(block)
    }

    fun hasPendingTasks(): Boolean = taskQueue.isNotEmpty()

    internal fun executeDispatchedTasks() {
        if (taskQueue.isNotEmpty()) {
            taskQueue.consumeAll {
                for (task in it) {
                    task.run()
                }
            }
        }
    }
}
