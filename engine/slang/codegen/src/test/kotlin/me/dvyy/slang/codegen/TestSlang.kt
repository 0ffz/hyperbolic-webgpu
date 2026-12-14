package me.dvyy.slang.codegen

import java.nio.file.Path
import kotlin.io.path.Path
import kotlin.io.path.toPath

/**
 * Shared setup for tests. libslang's path is passed in as a system property by the Gradle test task, [shaders] is a
 * snapshot of the hyperbolic project's shaders (`fixtures/project`), for testing against realistic layouts.
 */
object TestSlang {
    val native by lazy { SlangNative(Path(System.getProperty("slang.lib"))) }
    val shaders: Path by lazy { fixture("project") }
    val parser by lazy { SlangReflectionParser(native, listOf(shaders.resolve("lib"))) }

    const val PACKAGE = "me.dvyy.test"

    fun shader(path: String): Path = shaders.resolve(path)
    fun fixture(name: String): Path = TestSlang::class.java.getResource("/fixtures/$name")!!.toURI().toPath()

    fun specs(vararg files: Path) = SpecParser(files.map { parser.parseModule(it) }, PACKAGE)
}
