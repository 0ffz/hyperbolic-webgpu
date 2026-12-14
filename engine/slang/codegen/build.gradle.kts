plugins {
    id("jvm-library")
}

dependencies {
    testImplementation(kotlin("test"))
}

// Same lookup as the plugin's SlangLibrary.kt: `slang.lib`, otherwise next to slangc on the PATH.
val slangLibrary = providers.gradleProperty("slang.lib").orElse(providers.environmentVariable("PATH").map { path ->
    val slangc = path.split(File.pathSeparator).map { File(it, "slangc") }.firstOrNull { it.canExecute() }
        ?: error("Could not find slangc on the PATH, set the slang.lib property to the path of libslang-compiler.so")
    File(slangc.canonicalFile.parentFile.parentFile, "lib/libslang-compiler.so").path
})

tasks.test {
    useJUnitPlatform()
    jvmArgs("--enable-native-access=ALL-UNNAMED")
    systemProperty("slang.lib", slangLibrary.get())
}
