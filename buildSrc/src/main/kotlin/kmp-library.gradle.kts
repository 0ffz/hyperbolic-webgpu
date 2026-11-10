import org.jetbrains.kotlin.gradle.ExperimentalJsTestDsl

/**
 * Shared setup for the Kotlin Multiplatform library modules: JVM + browser JS targets, toolchain, and the JS test workaround.
 */
plugins {
    id("org.jetbrains.kotlin.multiplatform")
}

kotlin {
    jvmToolchain(25)

    jvm {
        compilerOptions {
            freeCompilerArgs.add("-Xlambdas=class")
        }
    }

    js {
        browser {
            @OptIn(ExperimentalJsTestDsl::class)
            test {
                chromium()
            }
        }
    }
}

val fixMochaTestHtml = tasks.register<FixMochaTestHtml>("fixMochaTestHtml") {
    testHtml = layout.buildDirectory.file("kotlinJsTest/dist/test.html")
    dependsOn(tasks.matching { it.name == "prepareWebpackBundleForKotlinJsTests" })
}

tasks.matching { it.name == "jsBrowserTest" }.configureEach {
    dependsOn(fixMochaTestHtml)
}
