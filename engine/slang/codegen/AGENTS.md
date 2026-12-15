# slang-codegen

Generates Kotlin `Struct`/`Ref` mirrors (see
`engine/slang/runtime/src/commonMain/kotlin/me/dvyy/slang/structs/Struct.kt`)
and enums from slang shaders, so host-side buffer layouts can't drift from the shaders. It reads layouts
through libslang's reflection API with Java FFM; nothing is parsed by hand.

The structure follows Danielle's vulkan-ffm codegen (`~/projects/vulkan-ffm/vulkan-codegen`): raw
reflection → specs → string-template generators with `KotlinCodeFile`. Keep new code in that style, since
she reviews against it.

Typical requests:
1. **"Generate X from the shader"**: mark the struct with `[HostStruct("<layout>")]` (see below), then run
   `./gradlew :shaders:generateShaderStructs`. If it uses an unsupported type, extend `SpecParser.typeSpec`.
2. **"Support type Y"**: add a `SlangTypeSpec` mapping and a test fixture. See "Shortcomings" for what's missing.
3. **Material/bind group generation** (planned next): reuse `SlangNative`/`SlangReflectionParser`. The shader
   parameters (`ParameterBlock<Material>` etc.) are reachable through the same reflection objects.

## Layout

| Path                                   | What it is                                                                                                                       |
|----------------------------------------|----------------------------------------------------------------------------------------------------------------------------------|
| `SlangNative.kt`                       | FFM bindings for the flat C API (`spReflection*`, legacy `spCreateCompileRequest`), plus one COM vtable call.                    |
| `SlangReflection.kt`                   | Raw reflected model: `ReflectedModule`/`ReflectedStruct`/`ReflectedType`, `LayoutRules`.                                         |
| `SlangReflectionParser.kt`             | Compiles one module (no codegen) and reads its structs, enums and layouts.                                                       |
| `SpecParser.kt`                        | Picks what to generate, validates, maps slang types to `SlangTypeSpec`. Collects all errors into one `SpecException`.            |
| `specs/`                               | `StructSpec`, `FieldSpec`, `EnumSpec`, `SlangTypeSpec` (with `wrapGet`/`wrapSet` like vulkan-ffm's `CTypeSpec`).                 |
| `KotlinCodeFile.kt`                    | Trimmed copy of vulkan-ffm's source file DSL, plus a `header` line.                                                              |
| `generateStruct.kt`, `generateEnum.kt` | Output templates.                                                                                                                |
| `Main.kt`                              | CLI used by the Gradle task: `<out dir> <package> <libslang> <search paths> <files...>`.                                         |
| `src/test/resources/fixtures/`         | `layouts.slang` (supported cases), `invalid.slang` (each error once), `project/` (snapshot of the hyperbolic project's shaders). |

This is the `codegen` project of the `engine/slang` build. Gradle wiring lives in the `gradle-plugin` project
(`SlangPlugin.kt`, plugin id `me.dvyy.slang`): `generateShaderStructs` is a `JavaExec` on a `slangCodegen` configuration
holding `me.dvyy.slang:codegen` at the plugin's version (substituted with this project in composite builds). The project
applying it sets the output package in `slang { packageName = ... }` (`me.dvyy.generated.shaders` in `hyperbolic-app`,
`me.dvyy.engine.ui.shaders` in `engine/ui`).
Generated code uses the `runtime` project (`me.dvyy.slang.structs`), which the plugin adds as an `api` dependency.
libslang is located by the plugin's `SlangLibrary.kt`: the `slang.lib` property, otherwise
`<slangc>/../lib/libslang-compiler.so`
from the PATH. Slang comes from nix, so that path includes the version and also acts as the cache key.

## Slang side

Each project has its own copy of `lib/host.slang` defining the attribute (e.g. `engine/ui/shaders/lib/host.slang`;
projects don't import each other's slang, and reflection matches the attribute by name). Modules import it with
`import "host";` (or `"../host"`).
Imports aren't transitive, so each module that uses the attribute needs its own import.

| Attribute | Use when the shader reads it via | Rules |
|---|---|---|
| `[HostStruct("storage")]` | `StructuredBuffer<T>` | WGSL target, `SLANG_LAYOUT_RULES_DEFAULT_STRUCTURED_BUFFER` |
| `[HostStruct("uniform")]` | `ConstantBuffer<T>`, `ParameterBlock<T>` | WGSL target, `SLANG_LAYOUT_RULES_DEFAULT_CONSTANT_BUFFER` |
| `[HostStruct("packed")]` | `ByteAddressBuffer.Load<T>` | SPIR-V target + `spSetTargetForceGLSLScalarBufferLayout` |

Only marked structs are generated. All enums declared in the input modules are generated.

## How reflection works (non-obvious parts)

- **One module per file.** Each file is compiled as its own translation unit, named after the file, and only
  its *own* declarations are read. Imported types are reported by the module that defines them, so nothing is
  generated twice. A struct or enum name declared in two modules is an error.
- **Two compile requests per module**: one WGSL, one SPIR-V with scalar layout. Slang's WGSL target ignores
  scalar layout in reflection. SPIR-V scalar layout was checked byte for byte against what WGSL emits for
  `Load<T>` (float3, float4x4, float2[2], int). Re-check this if slang changes how it lowers `ByteAddressBuffer`.
- **Module declarations need COM.** `IModule::getModuleReflection` has no C export. `SlangNative.moduleDecl`
  calls vtable slot 28, after checking that slot 22 (`getName`) returns the module name. Both slots were
  counted from `slang.h`: 3 `ISlangUnknown` + 14 `IComponentType` methods, then `IModule`'s own methods in
  order. Slang's COM interfaces are append-only, but if the check fails, recount them.
- **Enum cases** aren't reflectable declarations (they report kind 0, "unsupported"). They do show up as
  *fields of the enum type*, and `spReflectionVariable_GetDefaultValueInt` gives slang's evaluated value
  (implicit, sparse and hex values all work).
- **Enum-typed fields** keep their enum type through the C API (type kind 20), unlike `slangc -reflection-json`,
  which flattens them to `uint32`.
- Alternatives that were tried and rejected: `slangc -reflection-json` (no unreferenced types, no enums, no
  layout rules) and slangpy (bundles its own slang, and its Python enums reject decl kind 7 / type kind 20).

## Shortcomings

Things that are missing or rough, in rough priority order:

- **`[Flags]` enums** aren't detected (the attribute isn't exposed through reflection). They're generated as
  plain `enum class`, and `of()` throws on combined values. Detecting them probably needs `spReflectionDecl_findModifier`
  or a user attribute. Generating a `@JvmInline value class` with `or`/`and` (like vulkan-ffm's `generateEnum`)
  would fit.
- **Limited type mappings.** Only `float`, `int`/`uint` (both → `Int`, unsigned types are deliberately avoided),
  `float2-4` (→ `Vec{N}fStruct`), `float4x4` (→ `Mat4x4fStruct`), nested `[HostStruct]` structs, enums, and
  arrays of those reference types. Missing: `bool`, `half`, double, int/uint vectors, other matrix sizes, and
  arrays of scalars (would need indexed get/set functions instead of `Ref`s). Each is a clear build error today.
- **Matrix majorness isn't checked.** `float4x4` maps straight to `Mat4x4fStruct`, which writes columns. That
  matches current shaders, but a `row_major` qualifier or `-matrix-layout-*` flag would silently mismatch.
- **One layout per struct.** A struct used both in a `StructuredBuffer` and a `ConstantBuffer` can't get both
  layouts. It would need e.g. `FooUniform` as a second generated object, or several attribute arguments.
- **Usage isn't checked against the attribute.** Nothing verifies that a `[HostStruct("storage")]` struct is
  actually used in a `StructuredBuffer`. Walking the module's global parameters could catch a wrong layout choice.
- **Generic structs and structs inside namespaces** aren't visited (only top-level `struct` decls).
- **Enum underlying type** is assumed to be 32 bit (`getInt`/`setInt`).
- **Deprecated compile API.** The parser uses `spCreateCompileRequest` and friends, which slang marks deprecated
  but still exports. Moving to `ISession`/`IModule` means a few more COM vtable calls.
- **Nothing is released.** Global sessions and modules are never `release()`d. That's fine for the
  short-lived `JavaExec` process, but tests share one parser, so watch memory use if fixtures grow.
- **`compileSlangShaders`** (the WGSL → Kotlin string task, `CompileSlangShaders` in the plugin) still
  shells out to `slangc` instead of using this module's libslang bindings.
- **Struct naming is the slang name as is.** There's no rename option, so a clash with a Kotlin type means
  renaming the slang struct.

## Testing

`./gradlew -p engine/slang :codegen:test` (from the repo root; the slang build has no wrapper of its own). The test
task passes `slang.lib` as a system property (same lookup as the plugin, duplicated in `build.gradle.kts`) and enables
native access.

- `ShaderLayoutTests` pins layouts of `fixtures/project/`, a snapshot of the hyperbolic project's shaders (the slang
  build
  can't see the projects that use it). The snapshot doesn't follow shader changes; refresh it when testing against
  newer shaders matters.
- `GenerationTests` uses the fixtures and prints rendered output, which is handy for reviewing template changes.

The configuration cache is on in the builds using the plugin, so `generateShaderStructs` inputs must
stay serialisable: providers and files, no `Project` access at execution time.
