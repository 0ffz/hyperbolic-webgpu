plugins {
    `kotlin-dsl`
}

dependencies {
    // Provided by the project applying the plugin, only needed to hook into its source sets
    compileOnly(libs.kotlin.gradle.plugin)
}

gradlePlugin {
    plugins.register("slang") {
        id = "me.dvyy.slang"
        implementationClass = "me.dvyy.slang.gradle.SlangPlugin"
    }
}

// The plugin adds the codegen and runtime at its own version, read from this resource
tasks.processResources {
    val version = project.version.toString()
    inputs.property("version", version)
    filesMatching("me/dvyy/slang/gradle/version.txt") { expand("version" to version) }
}
