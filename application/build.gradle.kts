plugins {
    id(libs.plugins.kotlin.multiplatform.get().pluginId)
}

kotlin {
    js {
        binaries.executable()
        browser()
    }

    jvm {
    }

//    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
//    wasmJs {
//        binaries.executable()
//        browser()
//    }

    sourceSets {

        commonMain {
            dependencies {
                implementation(projects.hyperbolicApp)
            }
        }
        jsMain {
            // Served next to index.html so the ui module's readResource can fetch them (the JVM reads them from the classpath)
            resources.srcDir(rootDir.resolve("engine/ui/src/commonMain/resources"))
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
    // Memory usage configuration
    jvmArgs(
        //TODO decide on GC to use, serial might have a little less overhead than G1 and be fine for an app like this
//        "-XX:+UseSerialGC",
        "-XX:+UseCompactObjectHeaders",
        "-Xmx128m",
    )
    val jvmTarget = kotlin.targets.getByName<org.jetbrains.kotlin.gradle.targets.jvm.KotlinJvmTarget>("jvm")
    val mainCompilation = jvmTarget.compilations.getByName("main")
    classpath = files(mainCompilation.output.allOutputs, mainCompilation.runtimeDependencyFiles)

    javaLauncher = javaToolchains.launcherFor {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

kotlin {
    jvmToolchain(25)
}
