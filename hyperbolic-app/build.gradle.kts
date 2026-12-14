plugins {
    id("kmp-library")
    alias(miaLibs.plugins.kotlinx.serialization)
}

kotlin {
    sourceSets {
        commonMain {
            dependencies {
                api(libs.engine.core)
                api(projects.ui)
                implementation(projects.shaders)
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
