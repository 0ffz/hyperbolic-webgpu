package me.dvyy.slang.codegen

import java.io.File
import java.nio.file.Path
import kotlin.io.path.Path
import kotlin.io.path.exists
import kotlin.system.exitProcess

/**
 * Usage: `<output dir> <package> <libslang path> <search paths, path separated> <slang files...>`
 */
fun main(args: Array<String>) {
    require(args.size >= 5) { "Usage: <output dir> <package> <libslang path> <search paths> <slang files...>" }
    val outputDir = File(args[0])
    val packageName = args[1]
    val slangLibrary = Path(args[2])
    val searchPaths = args[3].split(File.pathSeparator).filter { it.isNotEmpty() }.map { Path(it) }
    val files = args.drop(4).map { Path(it) }

    check(slangLibrary.exists()) { "Could not find libslang at $slangLibrary" }
    files.forEach { check(it.exists()) { "Could not find shader $it" } }

    val specs = try {
        reflectSpecs(SlangNative(slangLibrary), searchPaths, files, packageName)
    } catch (e: SlangCompileException) {
        System.err.println(e.message)
        exitProcess(1)
    } catch (e: SpecException) {
        System.err.println(e.message)
        exitProcess(1)
    }

    if (outputDir.exists()) {
        outputDir.deleteRecursively()
    }
    outputDir.mkdirs()

    specs.enumSpecs.forEach { generateEnum(packageName, it).writeTo(outputDir) }
    specs.structSpecs.forEach { generateStruct(packageName, it).writeTo(outputDir) }
}

fun reflectSpecs(native: SlangNative, searchPaths: List<Path>, files: List<Path>, packageName: String): SpecParser {
    val parser = SlangReflectionParser(native, searchPaths)
    return SpecParser(files.map { parser.parseModule(it) }, packageName)
}
