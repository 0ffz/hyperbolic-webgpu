/** Kotlin JVM library on the same toolchain as the multiplatform modules. */
plugins {
    id("org.jetbrains.kotlin.jvm")
}

kotlin {
    jvmToolchain(25)
}
