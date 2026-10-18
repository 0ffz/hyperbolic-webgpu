package me.dvyy.slang.codegen

import me.dvyy.slang.codegen.specs.EnumCaseSpec
import me.dvyy.slang.codegen.specs.StructSpec
import kotlin.test.Test
import kotlin.test.assertEquals

/** Checks generated layouts for the project's shaders against the previously hand-written structs. */
class ShaderLayoutTests {
    private val specs = TestSlang.specs(
        TestSlang.shader("uniforms.slang"),
        TestSlang.shader("export/shader.slang"),
        TestSlang.shader("export/ui.slang"),
    )

    private fun struct(name: String) = specs.structSpecs.single { it.name == name }
    private val StructSpec.offsets get() = fields.associate { it.name to it.offset }

    @Test
    fun `HypQuad uses storage layout`() {
        val quad = struct("HypQuad")
        assertEquals(LayoutRules.Storage, quad.layout)
        assertEquals(48, quad.size)
        assertEquals(mapOf("rect" to 0, "color" to 16, "dataOffset" to 32, "type" to 36), quad.offsets)
    }

    @Test
    fun `HypTriangle is tightly packed`() {
        val triangle = struct("HypTriangle")
        assertEquals(LayoutRules.Packed, triangle.layout)
        assertEquals(36, triangle.size)
        assertEquals(4, triangle.alignment)
        assertEquals(mapOf("n0" to 0, "n1" to 12, "n2" to 24), triangle.offsets)
    }

    @Test
    fun `Camera uses uniform layout`() {
        val camera = struct("Camera")
        assertEquals(LayoutRules.Uniform, camera.layout)
        assertEquals(80, camera.size)
        assertEquals(mapOf("modelViewProjectionMatrix" to 0, "viewport" to 64), camera.offsets)
    }

    @Test
    fun `UiQuad uses storage layout`() {
        val quad = struct("UiQuad")
        assertEquals(80, quad.size)
        assertEquals(
            mapOf("rect" to 0, "color" to 16, "borderColor" to 32, "atlasBounds" to 48, "cornerRadius" to 64, "borderWidth" to 68),
            quad.offsets,
        )
    }

    @Test
    fun `enum cases match shader values`() {
        val elementType = specs.enumSpecs.single { it.name == "ElementType" }
        assertEquals(listOf(EnumCaseSpec("Triangle", 0), EnumCaseSpec("Point", 1)), elementType.cases)
    }
}
