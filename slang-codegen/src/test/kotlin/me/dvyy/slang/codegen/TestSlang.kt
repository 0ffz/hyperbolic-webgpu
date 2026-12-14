package me.dvyy.slang.codegen

import java.nio.file.Path
import kotlin.io.path.Path
import kotlin.io.path.toPath

/** Shared setup for tests, paths are passed in as system properties by the Gradle test task. */
object TestSlang {
    val native by lazy { SlangNative(Path(System.getProperty("slang.lib"))) }
    val shaders: Path = Path(System.getProperty("slang.shaders"))
    val parser by lazy { SlangReflectionParser(native, listOf(shaders.resolve("lib"))) }

    const val PACKAGE = "me.dvyy.test"

    fun shader(path: String): Path = shaders.resolve(path)
    fun fixture(name: String): Path = TestSlang::class.java.getResource("/fixtures/$name")!!.toURI().toPath()

    fun specs(vararg files: Path) = SpecParser(files.map { parser.parseModule(it) }, PACKAGE)
}
