plugins {
    id("kmp-library")
    alias(libs.plugins.kotlin.compose)
    alias(miaLibs.plugins.jetbrainsCompose) // only for compose.runtime's frame clock
}

kotlin {
    sourceSets {
        commonMain {
            dependencies {
                api(projects.memorysegment)
                api(libs.wgpu4k)
                api(libs.korge.foundation)
                api(libs.korge.image)
                api(libs.coroutines)
                api(miaLibs.androidx.collection)
                implementation(compose.runtime)
            }
        }
    }
}
