plugins {
    id("kmp-library")
    id("kotlinx-serialization")
    id("me.dvyy.slang")
}

// ui.slang plus the modules shared with apps' shaders (host, uniforms, vertexHelpers) in shaders/lib/.
// Apps currently import those by adding this lib folder to their own slang includeDirs.
slang {
    sourceDir = layout.projectDirectory.dir("shaders")
    packageName = "me.dvyy.engine.ui.shaders"
}

kotlin {
    sourceSets {
        commonMain {
            dependencies {
                api(projects.core)
                implementation(libs.kotlinx.serialization.json)
                api(libs.compose.ui.unit)
                implementation(libs.androidx.collection)
            }
        }
        commonTest {
            dependencies {
                implementation(libs.kotest.assertions)
                implementation(kotlin("test"))
            }
        }
    }
}
