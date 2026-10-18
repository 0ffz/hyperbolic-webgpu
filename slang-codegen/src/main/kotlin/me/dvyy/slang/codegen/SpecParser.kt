package me.dvyy.slang.codegen

import me.dvyy.slang.codegen.SlangNative.Companion.SLANG_SCALAR_TYPE_FLOAT32
import me.dvyy.slang.codegen.SlangNative.Companion.SLANG_SCALAR_TYPE_INT32
import me.dvyy.slang.codegen.SlangNative.Companion.SLANG_SCALAR_TYPE_UINT32
import me.dvyy.slang.codegen.specs.EnumCaseSpec
import me.dvyy.slang.codegen.specs.EnumSpec
import me.dvyy.slang.codegen.specs.FieldSpec
import me.dvyy.slang.codegen.specs.KotlinTypeSpec
import me.dvyy.slang.codegen.specs.SlangTypeSpec
import me.dvyy.slang.codegen.specs.StructSpec

/**
 * Decides what to generate from reflected modules and maps slang types to Kotlin ones.
 *
 * Structs are generated when marked with `[HostStruct("<layout>")]` (see `shaders/host.slang`), enums are always generated.
 * Problems are collected across all modules and reported together as a [SpecException].
 */
class SpecParser(
    private val modules: List<ReflectedModule>,
    private val packageName: String,
) {
    private val errors = mutableListOf<String>()

    val enumSpecs: List<EnumSpec> = modules.flatMap { module ->
        module.enums.map { enum ->
            EnumSpec(enum.name, module.name, enum.cases.map { EnumCaseSpec(it.name, it.value.toInt()) })
        }
    }.also { checkUnique(it.map { spec -> spec.name to spec.module }, "enum") }

    private val hostStructs: Map<String, Pair<ReflectedModule, ReflectedStruct>> = modules
        .flatMap { module -> module.structs.filter { it.hostAttribute != null }.map { module to it } }
        .also { checkUnique(it.map { (module, struct) -> struct.name to module.name }, "struct") }
        .associateBy { (_, struct) -> struct.name }

    val structSpecs: List<StructSpec> = hostStructs.values.mapNotNull { (module, struct) ->
        val argument = struct.hostAttribute!!.arguments.firstOrNull()
        val rules = LayoutRules.fromAttribute(argument) ?: run {
            errors += "${module.name}.${struct.name}: unknown layout \"$argument\", expected one of ${LayoutRules.entries.map { it.attributeName }}"
            return@mapNotNull null
        }
        val layout = struct.layouts.getValue(rules)
        StructSpec(
            name = struct.name,
            module = module.name,
            layout = rules,
            size = layout.size,
            alignment = layout.alignment,
            stride = layout.stride,
            fields = layout.fields.mapNotNull { field ->
                val context = "${module.name}.${struct.name}.${field.name}"
                typeSpec(field.type, rules, context)?.let { FieldSpec(field.name, field.offset, it) }
            },
        )
    }

    init {
        if (errors.isNotEmpty()) throw SpecException(errors)
    }

    private fun typeSpec(type: ReflectedType, rules: LayoutRules, context: String): SlangTypeSpec? = when (type) {
        is ReflectedType.Scalar -> when (type.scalarType) {
            SLANG_SCALAR_TYPE_FLOAT32 -> SlangTypeSpec.Float
            SLANG_SCALAR_TYPE_INT32, SLANG_SCALAR_TYPE_UINT32 -> SlangTypeSpec.Int
            else -> unsupported(type, context)
        }

        is ReflectedType.Vector if type.element.isFloat && type.count in 2..4 ->
            SlangTypeSpec.Reference(KotlinTypeSpec.engineStruct("Vec${type.count}fStruct"))

        is ReflectedType.Matrix if type.element.isFloat && type.rows == 4 && type.columns == 4 ->
            SlangTypeSpec.Reference(KotlinTypeSpec.engineStruct("Mat4x4fStruct"))

        is ReflectedType.Enum -> {
            if (enumSpecs.none { it.name == type.name }) errors += "$context: enum ${type.name} is not declared in any input module"
            SlangTypeSpec.enum(KotlinTypeSpec("$packageName.${type.name}", type.name))
        }

        is ReflectedType.Struct -> {
            val nestedRules = hostStructs[type.name]?.second?.hostAttribute?.arguments?.firstOrNull()
            if (nestedRules != rules.attributeName) {
                errors += "$context: nested struct ${type.name} must be marked [HostStruct(\"${rules.attributeName}\")] to match its parent"
            }
            SlangTypeSpec.Reference(KotlinTypeSpec("$packageName.${type.name}", type.name))
        }

        is ReflectedType.Array -> when (val element = typeSpec(type.element, rules, "$context[]")) {
            is SlangTypeSpec.Reference -> SlangTypeSpec.Array(element, type.count, type.stride)
            null -> null
            else -> unsupported(type, context, "arrays are only supported for vector, matrix and struct elements")
        }

        else -> unsupported(type, context)
    }

    private val ReflectedType.isFloat get() = this is ReflectedType.Scalar && scalarType == SLANG_SCALAR_TYPE_FLOAT32

    private val ReflectedStruct.hostAttribute get() = attributes.firstOrNull { it.name == HOST_STRUCT_ATTRIBUTE }

    private fun unsupported(type: ReflectedType, context: String, reason: String = "no Kotlin mapping"): Nothing? {
        errors += "$context: unsupported type ${type.name} ($reason)"
        return null
    }

    private fun checkUnique(declarations: List<Pair<String, String>>, kind: String) {
        declarations.groupBy({ it.first }, { it.second }).filterValues { it.size > 1 }.forEach { (name, declaredIn) ->
            errors += "$kind $name is declared in multiple modules: $declaredIn"
        }
    }

    companion object {
        /** Slang strips the `Attribute` suffix from the attribute struct's name. */
        const val HOST_STRUCT_ATTRIBUTE = "HostStruct"
    }
}

class SpecException(val errors: List<String>) : Exception("Invalid shader declarations:\n" + errors.joinToString("\n") { "  - $it" })
