// Loads the Kotlin plugins once for every project in this build, see the engine's root build.gradle.kts.
plugins {
    `kotlin-dsl` apply false
    id("jvm-library") apply false
    id("kmp-library") apply false
}
