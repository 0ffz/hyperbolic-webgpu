package me.dvyy.slang.gradle

import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property

/** The `slang { }` block. */
interface SlangExtension {
    /**
     * Folder with this project's slang files, `src/slang` by default. Files declaring a `[shader("...")]` entry point get
     * a generated Kotlin object with their WGSL code. `[HostStruct]` structs and enums in any file get Kotlin mirrors.
     */
    val sourceDir: DirectoryProperty

    /** Folders searched by `import`, `<sourceDir>/lib` by default. */
    val includeDirs: ConfigurableFileCollection

    /** Package of the generated structs and enums. */
    val packageName: Property<String>
}
