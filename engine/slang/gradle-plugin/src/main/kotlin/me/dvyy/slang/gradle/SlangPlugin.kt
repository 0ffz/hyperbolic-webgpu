package me.dvyy.slang.gradle

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.attributes.Usage
import org.gradle.api.tasks.JavaExec
import org.gradle.api.tasks.PathSensitivity
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.jvm.toolchain.JavaToolchainService
import org.gradle.kotlin.dsl.*
import org.gradle.process.CommandLineArgumentProvider
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import java.io.File
import javax.inject.Inject

/**
 * Generates Kotlin from a project's slang files and adds it to the Kotlin sources (`commonMain` for multiplatform,
 * `main` for JVM projects), along with the runtime the generated code needs:
 * - `compileSlangShaders`: WGSL code of each entry point module, see [CompileSlangShaders].
 * - `generateShaderStructs`: `[HostStruct]` structs and enums, through the codegen (see its AGENTS.md).
 */
abstract class SlangPlugin @Inject constructor(
    private val toolchains: JavaToolchainService,
) : Plugin<Project> {
    /** This plugin's version, codegen and runtime are added at the same one. */
    private val version = SlangPlugin::class.java.getResource("version.txt")!!.readText().trim()

    override fun apply(project: Project) {
        val extension = project.extensions.create<SlangExtension>("slang")
        extension.sourceDir.convention(project.layout.projectDirectory.dir("src/slang"))
        extension.includeDirs.convention(extension.sourceDir.dir("lib"))
        val slangSources = extension.sourceDir.asFileTree.matching { include("**/*.slang") }

        val compileSlangShaders = project.tasks.register<CompileSlangShaders>("compileSlangShaders") {
            description = "Compiles slang shaders into Kotlin classes with generated WGSL code"
            group = "slang"
            sources.from(slangSources)
            includeDirs.from(extension.includeDirs)
            slangcVersion = project.providers.exec { commandLine("slangc", "-v") }.standardOutput.asText
            outputDir = project.layout.buildDirectory.dir("generated/source/shaders/kotlin")
        }

        // The codegen runs in its own JVM (it needs JDK 25 and native access, Gradle's JVM may be older), from a
        // classpath resolved here. In a composite build the coordinates resolve to the slang build's codegen project.
        val codegen = project.configurations.dependencyScope("slangCodegen")
        project.dependencies.add(codegen.name, "me.dvyy.slang:codegen:$version")
        val codegenClasspath = project.configurations.resolvable("slangCodegenClasspath") {
            extendsFrom(codegen.get())
            attributes { attribute(Usage.USAGE_ATTRIBUTE, project.objects.named(Usage.JAVA_RUNTIME)) }
        }

        val generateShaderStructs = project.tasks.register<JavaExec>("generateShaderStructs") {
            description = "Generates Kotlin structs and enums from [HostStruct] declarations in slang shaders"
            group = "slang"
            val outputDir = project.layout.buildDirectory.dir("generated/source/shaderStructs/kotlin")
            val slangLibrary = project.providers.slangLibrary()
            val includeDirs = extension.includeDirs
            val packageName = extension.packageName

            inputs.files(slangSources).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("slangSources")
            inputs.files(includeDirs).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("includeDirs")
            inputs.property("packageName", packageName)
            // The library path includes slang's version on nix, so it doubles as a cache key.
            inputs.property("slangLibrary", slangLibrary)
            outputs.dir(outputDir).withPropertyName("outputDir")
            outputs.cacheIf { true }

            classpath = codegenClasspath.get()
            mainClass = "me.dvyy.slang.codegen.MainKt"
            javaLauncher = toolchains.launcherFor { languageVersion = JavaLanguageVersion.of(25) }
            jvmArgs("--enable-native-access=ALL-UNNAMED")
            argumentProviders.add(CommandLineArgumentProvider {
                listOf(
                    outputDir.get().asFile.path,
                    packageName.get(),
                    slangLibrary.get(),
                    includeDirs.files.joinToString(File.pathSeparator) { it.path },
                ) + slangSources.files.map { it.path }.sorted()
            })
        }

        val runtime = "me.dvyy.slang:runtime:$version"
        project.plugins.withId("org.jetbrains.kotlin.multiplatform") {
            project.extensions.getByType<KotlinMultiplatformExtension>().sourceSets.named("commonMain") {
                // Passing the tasks (not just their directories) makes compilation depend on them.
                kotlin.srcDir(compileSlangShaders)
                kotlin.srcDir(generateShaderStructs)
                dependencies { api(runtime) }
            }
        }
        project.plugins.withId("org.jetbrains.kotlin.jvm") {
            project.extensions.getByType<KotlinJvmProjectExtension>().sourceSets.named("main") {
                kotlin.srcDir(compileSlangShaders)
                kotlin.srcDir(generateShaderStructs)
                dependencies { api(runtime) }
            }
        }
    }
}
