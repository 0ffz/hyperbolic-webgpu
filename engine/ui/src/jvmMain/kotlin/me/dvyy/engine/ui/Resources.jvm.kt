package me.dvyy.engine.ui

private object ResourceAnchor

actual suspend fun readResource(path: String): ByteArray {
    val stream = ResourceAnchor::class.java.classLoader.getResourceAsStream(path)
        ?: error("Resource '$path' not found on the classpath")
    return stream.use { it.readBytes() }
}
