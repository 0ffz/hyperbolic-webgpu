plugins {
    id("kmp-library")
    alias(libs.plugins.kotlin.compose)
}

kotlin {
    sourceSets {
        commonMain {
            dependencies {
                api(projects.memorysegment)
                api(libs.wgpu4k)
//                api(libs.korge.foundation)
                implementation(libs.korge.image)
                api(libs.coroutines)
                api(miaLibs.androidx.collection)
                implementation(libs.compose.runtime) // for Time.composeFrameClock
            }
        }
    }
}
