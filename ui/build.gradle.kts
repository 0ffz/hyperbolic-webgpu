plugins {
    id("kmp-library")
    alias(miaLibs.plugins.kotlinx.serialization)
    alias(libs.plugins.kotlin.compose)
    alias(miaLibs.plugins.jetbrainsCompose) // for compose resources (the font atlas)
}

compose.resources {
    packageOfResClass = "me.dvyy.ui.generated.resources"
}

kotlin {
    sourceSets {
        commonMain {
            dependencies {
                api(projects.engine)
                api(projects.shaders)
                implementation(miaLibs.kotlinx.serialization.json)
                implementation(compose.components.resources)
                implementation(compose.runtime) // required on the classpath by the compose compiler plugin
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
