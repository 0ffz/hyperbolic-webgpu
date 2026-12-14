plugins {
    id("kmp-library")
    id("me.dvyy.slang")
}

// All Slang sources live in this module, in slang/. Files declaring a [shader("...")] entry point get a generated
// Kotlin class, shared modules live in slang/lib/ and are imported by name (`import host;`).
slang {
    sourceDir = layout.projectDirectory.dir("slang")
    packageName = "me.dvyy.generated.shaders"
}

kotlin {
    sourceSets {
        commonMain {
            dependencies {
                api(libs.engine.core)
            }
        }
    }
}
