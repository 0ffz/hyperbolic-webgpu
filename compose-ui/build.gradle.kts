plugins {
    id(libs.plugins.kotlin.multiplatform.get().pluginId)
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.20"
    alias(miaLibs.plugins.jetbrainsCompose)
}

kotlin {
    js { browser() }

    jvm {
    }

    sourceSets {
        commonMain {
            dependencies {
                implementation(compose.runtime)
                implementation("com.github.skydoves:compose-stable-marker:1.0.7")
                api("org.jetbrains.compose.ui:ui-unit:1.11.1")
            }
        }
    }
}

kotlin {
    jvmToolchain(25)
}
