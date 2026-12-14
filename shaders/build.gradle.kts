plugins {
    id("kmp-library")
}

// All Slang sources live in this module, in slang/. Files declaring a [shader("...")] entry point get a generated
// Kotlin class, shared modules live in slang/lib/ and are imported by name (`import host;`).
val slangDir = layout.projectDirectory.dir("slang")
val slangLibDir = slangDir.dir("lib")
val slangSources = fileTree(slangDir) { include("**/*.slang") }

val compileSlangShaders = tasks.register<CompileSlangShaders>("compileSlangShaders") {
    description = "Compiles slang shaders into Kotlin classes with generated WGSL code"
    group = "build"
    sources.from(slangSources)
    includeDirs.from(slangLibDir)
    slangcVersion = providers.exec { commandLine("slangc", "-v") }.standardOutput.asText
    outputDir = layout.buildDirectory.dir("generated/source/shaders/kotlin")
}

// The codegen tool is its own JVM project, consumed here as a plain runtime classpath rather than a dependency of our code.
val slangCodegen = configurations.dependencyScope("slangCodegen")
val slangCodegenClasspath = configurations.resolvable("slangCodegenClasspath") {
    extendsFrom(slangCodegen.get())
    attributes { attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME)) }
}

dependencies {
    slangCodegen(projects.slangCodegen)
}

val generateShaderStructs = tasks.register<JavaExec>("generateShaderStructs") {
    description = "Generates Kotlin structs and enums from [HostStruct] declarations in slang shaders"
    group = "build"
    val outputDir = layout.buildDirectory.dir("generated/source/shaderStructs/kotlin")
    val slangLibrary = slangLibrary
    // Locals, so the argument provider doesn't capture the script object (not allowed by the configuration cache)
    val slangLibDir = slangLibDir
    val slangSources = slangSources

    inputs.files(slangSources).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("slangSources")
    // The library path includes slang's version on nix, so it doubles as a cache key.
    inputs.property("slangLibrary", slangLibrary)
    outputs.dir(outputDir).withPropertyName("outputDir")
    outputs.cacheIf { true }

    classpath = slangCodegenClasspath.get()
    mainClass = "me.dvyy.slang.codegen.MainKt"
    javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(25) }
    jvmArgs("--enable-native-access=ALL-UNNAMED")
    argumentProviders.add(CommandLineArgumentProvider {
        listOf(outputDir.get().asFile.path, "me.dvyy.generated.shaders", slangLibrary.get(), slangLibDir.asFile.path) +
                slangSources.files.map { it.path }.sorted()
    })
}

kotlin {
    sourceSets {
        commonMain {
            // Passing the tasks (not just their directories) makes compilation depend on them.
            kotlin.srcDir(compileSlangShaders)
            kotlin.srcDir(generateShaderStructs)
            dependencies {
                // The generated structs implement the engine's Struct.
                api(libs.engine.core)
            }
        }
    }
}
