package me.dvyy.slang.codegen

import me.dvyy.slang.codegen.specs.KotlinTypeSpec
import org.intellij.lang.annotations.Language
import java.io.File

/**
 * A lightweight DSL for generating Kotlin source files using string templates.
 * Handles import collection and file output without external AST dependencies.
 *
 * Adapted from vulkan-ffm's codegen.
 */
data class KotlinCodeFile(
    val packageName: String,
    val fileName: String,
    val header: String? = null,
) {
    private val imports = mutableSetOf<String>()
    private val bodyBuilder = StringBuilder()

    /**
     * Adds an import statement to the file. Duplicate imports are automatically deduplicated.
     */
    fun import(fqn: String) {
        val inPackage = fqn.substringBeforeLast('.') == packageName
        if (fqn.isNotBlank() && fqn !in implicitImports && !inPackage) {
            imports.add(fqn)
        }
    }

    fun import(type: KotlinTypeSpec) = import(type.qualifiedName)

    /**
     * Appends raw code or string template to the file body.
     */
    context(depth: KotlinCodeDepth)
    fun append(@Language("kotlin", prefix = "class ExampleClass {\n", suffix = "}") code: String) {
        bodyBuilder.append(code.indent(depth.depth * 4))
    }

    /**
     * Appends a line of raw code or string template to the file body.
     */
    context(depth: KotlinCodeDepth)
    fun appendLine(@Language("kotlin", prefix = "class ExampleClass {\n", suffix = "}") line: String = "") {
        bodyBuilder.appendLine(line.indent(depth.depth * 4))
    }

    context(depth: KotlinCodeDepth)
    operator fun String.unaryPlus() {
        appendLine(this)
    }

    /**
     * Renders the complete Kotlin source file content.
     */
    fun render(): String = buildString {
        header?.let { appendLine(it) }
        appendLine("package $packageName")
        appendLine()

        if (imports.isNotEmpty()) {
            imports.sorted().forEach { appendLine("import $it") }
            appendLine()
        }

        append(bodyBuilder.toString().trimEnd())
        appendLine()
    }

    fun comment(string: String) = string.ifEmpty { null }?.let { "/** $it */\n" } ?: ""

    context(depth: KotlinCodeDepth)
    fun appendBlock(
        @Language("kotlin") line: String,
        block: context(KotlinCodeDepth) KotlinCodeFile.() -> Unit,
    ) {
        appendLine("$line {")
        context(KotlinCodeDepth(depth.depth + 1)) {
            block()
        }
        appendLine("}")
    }

    context(depth: KotlinCodeDepth)
    operator fun String.invoke(block: context(KotlinCodeDepth) KotlinCodeFile.() -> Unit) = appendBlock(this, block)

    /**
     * Writes the rendered Kotlin source code into the target output directory.
     */
    fun writeTo(outputDir: File) {
        val packageDir = File(outputDir, packageName.replace('.', '/'))
        packageDir.mkdirs()
        val targetFile = File(packageDir, "$fileName.kt")
        targetFile.writeText(render())
    }

    companion object {
        private val implicitImports = setOf(
            "kotlin.Int", "kotlin.Boolean", "kotlin.Float", "kotlin.Double",
            "kotlin.Long", "kotlin.Short", "kotlin.Byte", "kotlin.String",
            "kotlin.Unit", "kotlin.Any", "kotlin.Array", "kotlin.List"
        )
        private val kotlinKeywords = setOf(
            "in", "is", "val", "var", "object", "fun", "class", "typealias", "package",
            "interface", "when", "try", "catch", "finally", "return", "throw", "super", "this"
        )

        fun escape(name: String): String =
            if (name in kotlinKeywords || name.firstOrNull()?.isDigit() == true) "`$name`" else name

        inline operator fun invoke(
            packageName: String,
            fileName: String,
            header: String? = null,
            block: context(KotlinCodeDepth) KotlinCodeFile.() -> Unit,
        ) = KotlinCodeFile(packageName, fileName, header).apply {
            with(KotlinCodeDepth(0)) { block() }
        }
    }
}

/**
 * Extension helper to indent string blocks by a specified number of spaces.
 */
fun String.indent(spaces: Int): String {
    val prefix = " ".repeat(spaces)
    return lines().joinToString("\n") { if (it.isBlank()) "" else "$prefix$it" }
}

data class KotlinCodeDepth(val depth: Int)
