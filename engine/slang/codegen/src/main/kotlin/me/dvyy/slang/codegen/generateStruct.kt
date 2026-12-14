package me.dvyy.slang.codegen

import me.dvyy.slang.codegen.KotlinCodeFile.Companion.escape
import me.dvyy.slang.codegen.specs.KotlinTypeSpec.Companion.MEMORY_SEGMENT_PACKAGE
import me.dvyy.slang.codegen.specs.KotlinTypeSpec.Companion.STRUCTS_PACKAGE
import me.dvyy.slang.codegen.specs.SlangTypeSpec
import me.dvyy.slang.codegen.specs.StructSpec

/**
 * Generates a `Struct<T>` object for [struct] with a `Ref<T>` extension per field, see `Struct.kt` in the runtime module for the format.
 */
fun generateStruct(packageName: String, struct: StructSpec) =
    KotlinCodeFile(packageName, struct.name, generatedHeader(struct.module)) {
        val name = escape(struct.name)
        import("$STRUCTS_PACKAGE.Ref")
        import("$STRUCTS_PACKAGE.Struct")

        +"/** Mirrors `${struct.name}` in ${struct.module}.slang, using ${struct.layout.attributeName} layout rules. */"
        "object $name : Struct<$name>" {
            +"override val byteSize = ${struct.size}"
            +"override val alignment = ${struct.alignment}"
            // Struct's default stride is byteSize rounded up to alignment, only override when slang disagrees
            val defaultStride = (struct.size + struct.alignment - 1) / struct.alignment * struct.alignment
            if (struct.stride != defaultStride) +"override val stride = ${struct.stride}"
        }

        struct.fields.forEach { field ->
            val fieldName = escape(field.name)
            appendLine()
            when (val type = field.type) {
                is SlangTypeSpec.Value -> {
                    import(type.type)
                    import("$MEMORY_SEGMENT_PACKAGE.MemorySegment")
                    import("$MEMORY_SEGMENT_PACKAGE.get${type.accessor}")
                    import("$MEMORY_SEGMENT_PACKAGE.set${type.accessor}")
                    +"""
                    |context(m: MemorySegment)
                    |var Ref<$name>.$fieldName: ${type.type.simpleName}
                    |    get() = ${type.wrapGet("m.get${type.accessor}(offset + ${field.offset})")}
                    |    set(value) = m.set${type.accessor}(offset + ${field.offset}, ${type.wrapSet("value")})
                    """.trimMargin()
                }

                is SlangTypeSpec.Reference -> {
                    import(type.type)
                    +"val Ref<$name>.$fieldName get() = Ref<${type.type.simpleName}>(offset + ${field.offset})"
                }

                is SlangTypeSpec.Array -> {
                    import(type.type)
                    +"""
                    |/** Element [index] of ${type.count}. */
                    |fun Ref<$name>.$fieldName(index: Int) = Ref<${type.type.simpleName}>(offset + ${field.offset} + index * ${type.stride})
                    """.trimMargin()
                }
            }
        }
    }

fun generatedHeader(module: String) = "// Generated from $module.slang by slang-codegen. Do not edit."
