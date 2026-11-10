package me.dvyy.slang.codegen

import me.dvyy.slang.codegen.specs.EnumCaseSpec
import me.dvyy.slang.codegen.specs.StructSpec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Checks generated layouts for the project's shaders against the previously hand-written structs. */
class ShaderLayoutTests {
    private val specs = TestSlang.specs(
        TestSlang.shader("uniforms.slang"),
        TestSlang.shader("hyperbolic.slang"),
        TestSlang.shader("export/shader.slang"),
        TestSlang.shader("export/ui.slang"),
    )

    private fun struct(name: String) = specs.structSpecs.single { it.name == name }
    private val StructSpec.offsets get() = fields.associate { it.name to it.offset }

    /** Asserts these fields exist at these offsets, other fields may be added or reordered after them. */
    private fun StructSpec.assertHasFields(expected: Map<String, Int>) {
        for ((name, offset) in expected) assertEquals(offset, offsets[name], "offset of $name in ${this.name}")
    }

    @Test
    fun `every struct has an in-bounds, ordered, aligned layout`() {
        for (spec in specs.structSpecs) {
            val offsets = spec.fields.map { it.offset }
            assertEquals(offsets.sorted(), offsets, "${spec.name} fields are in declaration order")
            assertTrue(offsets.all { it >= 0 && it < spec.size }, "${spec.name} fields lie within its size")
            assertTrue(offsets.all { it % 4 == 0 }, "${spec.name} fields are 4-byte aligned")
            assertTrue(spec.alignment >= 4 && spec.size % spec.alignment == 0, "${spec.name} size is a multiple of its alignment")
            assertTrue(spec.stride >= spec.size, "${spec.name} stride fits its size")
        }
    }

    @Test
    fun `HypQuad uses storage layout`() {
        val quad = struct("HypQuad")
        assertEquals(LayoutRules.Storage, quad.layout)
        // vec4 members are 16-byte aligned under storage rules
        assertEquals(0, quad.alignment % 16)
        quad.assertHasFields(mapOf("rect" to 0, "color" to 16, "dataOffset" to 32, "type" to 36))
    }

    @Test
    fun `packed structs have no alignment padding`() {
        for (name in listOf("HypTriangle", "HypGeodesic", "HypCircle", "HyperbolicPoint")) {
            val packed = struct(name)
            assertEquals(LayoutRules.Packed, packed.layout, name)
            assertEquals(4, packed.alignment, name)
        }
        struct("HypTriangle").assertHasFields(mapOf("n0" to 0, "n1" to 12, "n2" to 24))
        // radius directly follows the 12 byte center, which std430 would have padded.
        struct("HypCircle").assertHasFields(mapOf("center" to 0, "radius" to 12))
    }

    @Test
    fun `Camera uses uniform layout`() {
        val camera = struct("Camera")
        assertEquals(LayoutRules.Uniform, camera.layout)
        camera.assertHasFields(mapOf("modelViewProjectionMatrix" to 0))
        assertTrue("viewport" in camera.offsets)
    }

    @Test
    fun `UiQuad uses storage layout`() {
        val quad = struct("UiQuad")
        assertEquals(LayoutRules.Storage, quad.layout)
        quad.assertHasFields(mapOf("rect" to 0, "color" to 16, "borderColor" to 32, "atlasBounds" to 48, "cornerRadius" to 64, "borderWidth" to 68))
    }

    @Test
    fun `enum cases match shader values`() {
        val elementType = specs.enumSpecs.single { it.name == "ElementType" }
        // New cases may be added, but existing values are baked into the host code and must stay put.
        val cases = elementType.cases.associate { it.name to it.value }
        assertEquals(mapOf("Triangle" to 0, "Point" to 1), cases.filterKeys { it in setOf("Triangle", "Point") })
        assertEquals(cases.size, cases.values.toSet().size, "case values are unique")
    }
}
