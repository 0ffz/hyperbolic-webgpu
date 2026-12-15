#import "/lib/template.typ": *

= 🚧 Shader conventions

This project uses #link("https://shader-slang.org/")[Slang] for its shaders. This is a cross-platform shading language which can compile to different render APIs. Currently, we only compile to WebGPU, with both browser and desktop targets using it under the hood via #link("https://github.com/wgpu4k/wgpu4k")[wgpu4k].

Some code generation is provided to create bindings for shaders in `hyperbolic-app/shaders` and `engine/ui/shaders` (any file declaring a `[shader("...")]` entry point; imported modules live in `lib/`), as well as annotations to export structs when uploading data from Kotlin.