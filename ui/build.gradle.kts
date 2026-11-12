plugins {
    id("kmp-library")
    alias(miaLibs.plugins.kotlinx.serialization)
    alias(libs.plugins.kotlin.compose)
}

kotlin {
    sourceSets {
        commonMain {
            dependencies {
                api(projects.engine)
                api(projects.shaders)
                implementation(miaLibs.kotlinx.serialization.json)
                implementation(libs.compose.runtime) // required on the classpath by the compose compiler plugin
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
