package me.dvyy.slang.gradle

import org.gradle.api.provider.Provider
import org.gradle.api.provider.ProviderFactory
import java.io.File

/**
 * Path to `libslang-compiler.so`, used by the codegen for reflection.
 *
 * Set `slang.lib` to override, otherwise resolved relative to the `slangc` found on the PATH (`<prefix>/bin/slangc` -> `<prefix>/lib`).
 * The resolved path includes the slang version on nix, so it doubles as a cache key for tasks that use it.
 */
internal fun ProviderFactory.slangLibrary(): Provider<String> =
    gradleProperty("slang.lib").orElse(environmentVariable("PATH").map { path ->
        val slangc = path.split(File.pathSeparator).map { File(it, "slangc") }.firstOrNull { it.canExecute() }
            ?: error("Could not find slangc on the PATH, set the slang.lib property to the path of libslang-compiler.so")
        val lib = File(slangc.canonicalFile.parentFile.parentFile, "lib/libslang-compiler.so")
        check(lib.exists()) { "Could not find ${lib.path} next to slangc, set the slang.lib property to override" }
        lib.path
    })
