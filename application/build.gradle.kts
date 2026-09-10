import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.plugin.mpp.apple.XCFramework

plugins {
    id(libs.plugins.kotlin.multiplatform.get().pluginId)
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(22))
    }
}

kotlin {
    js {
        binaries.executable()
        browser()
    }

    jvm {
        // On to make "JavaExec" work, else we got SourceSet with name 'main' not found, see https://youtrack.jetbrains.com/issue/KT-42683
        compilerOptions {
            jvmTarget = JvmTarget.JVM_22
        }
    }

//    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
//    wasmJs {
//        binaries.executable()
//        browser()
//    }

    sourceSets {

        commonMain {
            dependencies {
                implementation(projects.shared)
            }
        }
    }

    compilerOptions {
        allWarningsAsErrors = true
    }
}

enum class Os {
    Linux,
    Windows,
    MacOs
}

enum class Architecture {
    X86_64,
    AARCH64
}

object Platform {
    val os: Os
        get() = System.getProperty("os.name").let { name ->
            when {
                arrayOf("Linux", "SunOS", "Unit").any { name.startsWith(it) } -> Os.Linux
                arrayOf("Mac OS X", "Darwin").any { name.startsWith(it) } -> Os.MacOs
                arrayOf("Windows").any { name.startsWith(it) } -> Os.Windows
                else -> error("Unrecognized or unsupported operating system.")
            }
        }

    val architecture: Architecture
        get() = System.getProperty("os.arch").let { architecture ->
            when (architecture) {
                "aarch64" -> Architecture.AARCH64
                "x86_64", "amd64" -> Architecture.X86_64
                else -> error("Unrecognized or unsupported architecture $architecture.")
            }
        }

}

tasks.register<JavaExec>("runJvm") {
    group = "run"
    mainClass = "MainKt"
    if (Platform.os == Os.MacOs) {
        jvmArgs(
            "-XstartOnFirstThread",
            "--add-opens=java.base/java.lang=ALL-UNNAMED",
            "--enable-native-access=ALL-UNNAMED"
        )
    } else {
        jvmArgs(
            "--add-opens=java.base/java.lang=ALL-UNNAMED",
            "--enable-native-access=ALL-UNNAMED"
        )
    }
    classpath = sourceSets["main"].runtimeClasspath

    javaLauncher = javaToolchains.launcherFor {
        languageVersion = JavaLanguageVersion.of(22)
    }
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(22))
    }
}
