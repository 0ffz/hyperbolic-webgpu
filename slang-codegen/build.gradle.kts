plugins {
    id("org.jetbrains.kotlin.jvm")
}

dependencies {
    testImplementation(kotlin("test"))
}

kotlin {
    jvmToolchain(25)
}

tasks.test {
    useJUnitPlatform()
    jvmArgs("--enable-native-access=ALL-UNNAMED")
    systemProperty("slang.lib", slangLibrary.get())
    systemProperty("slang.shaders", rootProject.file("shared/shaders").path)
    inputs.dir(rootProject.file("shared/shaders")).withPathSensitivity(PathSensitivity.RELATIVE)
}
