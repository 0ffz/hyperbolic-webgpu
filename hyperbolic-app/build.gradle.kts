plugins {
    id("kmp-library")
    alias(miaLibs.plugins.kotlinx.serialization)
    id("me.dvyy.slang")
}

// The editor's Slang sources, in shaders/. Files declaring a [shader("...")] entry point get a generated Kotlin class,
// modules in shaders/lib/ are imported by name (`import hyperbolic;`).
slang {
    sourceDir = layout.projectDirectory.dir("shaders")
    packageName = "me.dvyy.generated.shaders"
}

kotlin {
    sourceSets {
        commonMain {
            dependencies {
                api(libs.engine.core)
                api(libs.engine.ui)
                implementation(miaLibs.kotlinx.serialization.json)
                implementation(miaLibs.kotlinx.collections.immutable)
                implementation(libs.filekit.dialogs)
            }
        }
        commonTest {
            dependencies {
                implementation(miaLibs.kotest.assertions)
                implementation(kotlin("test"))
            }
        }
    }
}
