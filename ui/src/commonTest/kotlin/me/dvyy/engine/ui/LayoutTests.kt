package me.dvyy.engine.ui

import androidx.compose.ui.unit.IntSize
import asArrayBuffer
import korlibs.datastructure.IntArrayDeque
import korlibs.datastructure.IntStack
import me.dvyy.engine.buffers.localStorageBuffer
import me.dvyy.engine.helpers.ReusableList
import me.dvyy.engine.ui.layout.*
import me.dvyy.generated.shaders.UiQuad
import me.dvyy.memorysegment.toIntArray
import kotlin.test.Test

class LayoutTests {
    @Test
    fun `column layouts`() {
        val ui = UI(
            localStorageBuffer(UiQuad, 1000),
        )
        ui.use(1920, 1080) {
            column {
                rect(100.dp, 100.dp)
                column(width = Wrap.atMost(500.dp).atLeast(400.dp)) {
                    rect(200.dp, 50.dp)
                    rect(200.dp, 100.dp)
                    rect(Fill, 200.dp)
                }
            }
        }
        var i = 0
        ui.layout.forEach {
            println("[${i++}] x: ${it.x}, y: ${it.y}, width: ${it.width}, height: ${it.height}, parent: ${it.parent}, end: ${it.end}")
        }
    }
}