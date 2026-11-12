package me.dvyy.engine.ui

/**
 * Reads a file bundled from this module's `commonMain/resources`, e.g. `"ui/atlas.png"`. From the classpath on
 * the JVM, and fetched relative to the page on JS (the application copies the files next to its index.html).
 *
 * Replaces compose resources' `Res.readBytes`, whose plugin pulled in JetBrains Compose's ui and Skiko.
 */
expect suspend fun readResource(path: String): ByteArray
