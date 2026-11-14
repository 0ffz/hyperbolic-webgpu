plugins {
    id("kmp-library")
    alias(miaLibs.plugins.kotlinx.serialization)
}

kotlin {
    sourceSets {
        commonMain {
            dependencies {
                api(projects.engine)
                api(projects.shaders)
                implementation(miaLibs.kotlinx.serialization.json)
                implementation(libs.compose.runtime) // required on the classpath by the compose compiler plugin
                implementation(libs.compose.ui.unit)
                implementation(libs.androidx.collection)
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
