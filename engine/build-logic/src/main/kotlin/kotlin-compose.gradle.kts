/**
 * Compose compiler plugin. Wrapped in a convention plugin since an included plugin build only exposes the plugins it
 * defines, not the ones on its classpath.
 */
plugins {
    id("org.jetbrains.kotlin.plugin.compose")
}
