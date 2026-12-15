plugins {
    `kotlin-dsl`
}

dependencies {
    // Applied through the convention plugins in src/main/kotlin (an included build only exposes plugins it defines)
    implementation(libs.kotlin.gradle.plugin)
    implementation(libs.compose.compiler.gradle.plugin)
    implementation(libs.kotlin.serialization.gradle.plugin)
}
