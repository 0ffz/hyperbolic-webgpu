// Runtime for generated code: the Struct/Ref format and the vector/matrix structs slang types map to.
plugins {
    id("kmp-library")
}

kotlin {
    sourceSets {
        commonMain {
            dependencies {
                api(projects.memorysegment)
            }
        }
    }
}
