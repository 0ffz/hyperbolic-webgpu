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
    val slangDir = rootProject.layout.projectDirectory.dir("shaders/slang")
    systemProperty("slang.shaders", slangDir.asFile.path)
    inputs.dir(slangDir).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("slangShaders")
}
