package me.dvyy.engine.ui

import kotlinx.browser.window
import kotlinx.coroutines.await
import org.khronos.webgl.ArrayBuffer
import org.khronos.webgl.Int8Array

actual suspend fun readResource(path: String): ByteArray {
    val response = window.fetch(path).await()
    check(response.ok) { "Failed to fetch resource '$path': ${response.status} ${response.statusText}" }
    val buffer: ArrayBuffer = response.arrayBuffer().await()
    // A Kotlin/JS ByteArray is an Int8Array
    return Int8Array(buffer).unsafeCast<ByteArray>()
}
