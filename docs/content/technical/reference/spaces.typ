#import "/lib/template.typ": *
#import "/figures/diagrams-3d.typ"

= 🚧 Coordinate spaces <ref:coord-spaces>

This application often converts between different spaces. This reference provides info about each space, how to visually think of them, and how the implementation tries to prevent errors caused by working in the wrong space.

== Enforcing correct spaces in code

We provide a sealed `Space` interface with the following singletons implementing it: `NDC`, `Chart` `Px`, `World`, `View`.

Our vector, matrix, and other primitives take this as a generic parameter purely for type safety. When compiled, it gets erased, but in code it prevents mistakes and forces you to explicitly convert between spaces. For instance, `Mat3` and `Mat4` take two parameters, explicitly declaring input and output space, viewport has one typed `Mat4<World, View>` which allows multiplying a `Vec4<World>` and returns `Vec4<View>`.

== Space overview

=== Normalized Device Coordinates

// TODO Explain difference between clip space and NDC, might be best to rename this usage internally

The exact details differ between graphics APIs but WebGPU uses $(-1, -1, 0)$ as the close bottom left corner of the cube, $(1, 1, 1)$ as the far top-right corner.

Reference for WebGPU #link("https://carmencincotti.com/2022-05-02/homogeneous-coordinates-clip-space-ndc/")[Homogeneous Coordinates, Clip Space, and NDC | WebGPU]

=== Pixel space

Position from the top-left corner of the screen in pixels. For instance at a common resolution this would cover $[0, 1920] times [0, 1080]$

=== View space

=== World space

=== Chart space

== Example rendering the Poincaré Disk

== Further reading

