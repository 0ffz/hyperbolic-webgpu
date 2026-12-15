// Declares the Kotlin plugins once for every project in this build, otherwise each subproject loads its own copy of
// the Kotlin Gradle plugin (fails once the js target applies NodeJsRootPlugin).
plugins {
    id("kmp-library") apply false
    id("kotlin-compose") apply false
    id("kotlinx-serialization") apply false
    id("me.dvyy.slang") apply false
}
