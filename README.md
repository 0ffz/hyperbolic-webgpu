# Hyperbolic rendering

## Prior-work and thanks

- [NonEuclid](https://www.chilcoatstudios.com/NonEuclid/NonEuclid.html), another hyperbolic construction project which inspired some design for this application
- [GeoGebra](https://www.geogebra.org/calculator) and [Desmos](https://www.desmos.com/) for their work on geometric construction tools
- [Kool](https://github.com/kool-engine/kool), a Kotlin Multiplatform graphics engine which I've previously used and whose implementation I've referenced here when building the graphics engine for this project
- [wgpu4k](https://github.com/wgpu4k/wgpu4k), the Kotlin Multiplatform WebGPU bindings that made the above possible
- The UI framework used for this project (`TinyGUI`) is mostly llm-generated code derived from [ImGUI](https://github.com/ocornut/imgui/) for components and [Clay](https://github.com/nicbarker/clay) for the flexbox-like layout system. I wish to rewrite this portion with care in the future, perhaps as a proper standalone library for future projects
- [Crafting interpreters](https://craftinginterpreters.com/), for its fantastic introduction to interpreters. Our algebra system is basically just `jlox` in disguise ;)
- Lastly all the papers, blog posts, and websites cited in the guides

## Prerequisites

- JDK 25
- A recent version of Chrome or Firefox Nightly for web browser execution. Check compatibility [here][chart].

## How to run the project

1. On desktop: `./gradlew runJvm`
2. On web js: `./gradlew jsBrowserDevelopmentRun`
3. On web wasm: `./gradlew wasmJsBrowserDevelopmentRun`

[chart]: https://caniuse.com/webgpu
