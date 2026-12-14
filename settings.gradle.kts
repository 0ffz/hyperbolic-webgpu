rootProject.name = "webgpu-application"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
    // The slang plugin (shader codegen), part of the engine build
    includeBuild("engine/slang")
    repositories {
        gradlePluginPortal()
        google()
        mavenCentral()
        maven("https://repo.mineinabyss.com/releases")
        maven("https://repo.mineinabyss.com/snapshots")
//        maven("https://maven.pkg.jetbrains.space/public/p/compose/dev")
    }
}

dependencyResolutionManagement {
    val miaLibs: String by settings
    repositories {
        google()
        mavenCentral()
        maven("https://repo.mineinabyss.com/releases")
        maven("https://repo.mineinabyss.com/snapshots")
        //wgpu4k snapshot & preview repository
//        maven("https://gitlab.com/api/v4/projects/25805863/packages/maven")

    }

    versionCatalogs {
        create("miaLibs").from("com.mineinabyss:catalog:$miaLibs")
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}


val useAndroid: String by settings

include("shaders", "ui", "hyperbolic-app", "application")

// The engine is its own build (moving to a separate repo later), me.dvyy.engine:* dependencies resolve to its projects
includeBuild("engine")
