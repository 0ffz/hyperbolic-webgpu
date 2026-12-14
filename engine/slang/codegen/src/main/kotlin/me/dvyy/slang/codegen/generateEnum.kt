package me.dvyy.slang.codegen

import me.dvyy.slang.codegen.KotlinCodeFile.Companion.escape
import me.dvyy.slang.codegen.specs.EnumSpec

/**
 * Generates an `enum class` for [enum], with [id] matching the slang value.
 */
fun generateEnum(packageName: String, enum: EnumSpec) =
    KotlinCodeFile(packageName, enum.name, generatedHeader(enum.module)) {
        val name = escape(enum.name)
        +"/** Mirrors `${enum.name}` in ${enum.module}.slang. */"
        "enum class $name(val id: Int)" {
            enum.cases.forEach { +"${escape(it.name)}(${it.value})," }
            +";"
            appendLine()
            "companion object" {
                "fun of(id: Int): $name = when (id)" {
                    enum.cases.forEach { +"${it.value} -> ${escape(it.name)}" }
                    +"else -> error(\"Unknown $name id ${'$'}id\")"
                }
            }
        }
    }
