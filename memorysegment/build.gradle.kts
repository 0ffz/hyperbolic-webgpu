plugins {
    id(libs.plugins.kotlin.multiplatform.get().pluginId)
}

kotlin {
    js { browser() }

    jvm {
    }
}

kotlin {
    jvmToolchain(25)
}
