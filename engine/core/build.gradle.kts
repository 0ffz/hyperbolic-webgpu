plugins {
    id("kmp-library")
    id("kotlin-compose")
}

kotlin {
    sourceSets {
        commonMain {
            dependencies {
                api(libs.slang.runtime)
                api(libs.wgpu4k)
//                api(libs.korge.foundation)
                implementation(libs.korge.image)
                api(libs.coroutines)
                api(libs.androidx.collection)
                implementation(libs.compose.runtime) // for Time.composeFrameClock
            }
        }
    }
}
