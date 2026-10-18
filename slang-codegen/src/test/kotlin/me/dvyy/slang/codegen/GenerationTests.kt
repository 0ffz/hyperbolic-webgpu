package me.dvyy.slang.codegen

import me.dvyy.slang.codegen.specs.EnumCaseSpec
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class GenerationTests {
    private val specs by lazy { TestSlang.specs(TestSlang.fixture("layouts.slang")) }

    private fun render(name: String) = specs.structSpecs.single { it.name == name }
        .let { generateStruct(TestSlang.PACKAGE, it).render() }
        .also { println(it) }

    @Test
    fun `only marked structs are generated`() {
        assertEquals(setOf("Inner", "Outer", "Packed"), specs.structSpecs.map { it.name }.toSet())
    }

    @Test
    fun `enum values are evaluated by slang`() {
        val sparse = specs.enumSpecs.single { it.name == "Sparse" }
        assertEquals(listOf(EnumCaseSpec("A", 3), EnumCaseSpec("B", 4), EnumCaseSpec("C", 16)), sparse.cases)
        println(generateEnum(TestSlang.PACKAGE, sparse).render())
    }

    @Test
    fun `nested struct, matrix and arrays`() {
        val code = render("Outer")
        assertContains(code, "val Ref<Outer>.m get() = Ref<Mat4x4fStruct>(offset + 0)")
        assertContains(code, "val Ref<Outer>.inner get() = Ref<Inner>(offset + 64)")
        assertContains(code, "fun Ref<Outer>.points(index: Int) = Ref<Vec2fStruct>(offset + 80 + index * 8)")
        assertContains(code, "fun Ref<Outer>.inners(index: Int) = Ref<Inner>(offset + 112 + index * 16)")
        assertContains(code, "import me.dvyy.engine.structs.Mat4x4fStruct")
    }

    @Test
    fun `enum fields convert through ids`() {
        val code = render("Inner")
        assertContains(code, "var Ref<Inner>.s: Sparse")
        assertContains(code, "get() = Sparse.of(m.getInt(offset + 12))")
        assertContains(code, "set(value) = m.setInt(offset + 12, value.id)")
    }

    @Test
    fun `packed layout`() {
        val packed = specs.structSpecs.single { it.name == "Packed" }
        assertEquals(listOf(0, 12, 24), packed.fields.map { it.offset })
        assertEquals(28, packed.size)
        render("Packed")
    }

    @Test
    fun `invalid declarations are reported together`() {
        val exception = assertFailsWith<SpecException> { TestSlang.specs(TestSlang.fixture("invalid.slang")) }
        println(exception.message)
        assertEquals(4, exception.errors.size, exception.message)
        assertContains(exception.errors[0], "unknown layout \"bogus\"")
        assertContains(exception.message!!, "nested struct Plain must be marked [HostStruct(\"uniform\")]")
        assertContains(exception.message!!, "unsupported type bool")
        assertContains(exception.message!!, "UsesPlain.values: unsupported type float[2]")
    }
}
