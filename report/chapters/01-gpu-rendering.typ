#import "../lib/template.typ": *
#import "../figures/diagrams.typ"

= Intro to GPU rendering

#definition[A *vertex* is a list of properties in $RR^n$.]
#example[Let $V_a$ have $("color" in RR^4, "position" in RR^2)$.]

#definition[
  A *vertex shader* is a function $f: V_a -> V_b$ that maps a vertex to another vertex.
]

#definition[
  A *fragment shader* is a function $f: V -> RR^4$ that outputs a color at a vertex.
]

=== Interpolation

The GPU interpolates vertices in triangles for each pixel on screen using an affine
transformation.

#example[
  Let $V$ have $"pos" in RR^2$, $u in RR$.

  #figure(
    diagrams.interpolation,
    caption: [Fragment samples are taken along the plane of the shaded region.],
  )<fig:interpolation>
]

=== Normalized Device Coodinates (NDC)

Positions are passed into the fragment shader in NDC, arranged as $[-1, 1]^2$ like so:

#figure(
  diagrams.screen-space,
  caption: [The fragment shader is evaluated at each pixel inside the shaded region.],
)<fig:screen-space>

=== Tesselation

Throughout this project we'll also use a common idea in computer graphics called #link("https://en.wikipedia.org/wiki/Tessellation_(computer_graphics)")[Tesselation].
This is simply the process of dividing a shape into connected triangles.
These do not need to be aligned to any axes but in general for optimal rendering we want to minimize both the number of triangles per shape, as well as the number of pixels (i.e. area in NDC) they cover.

#figure(
  diagrams.tessellation,
  caption: [An arbitrary polygon split into triangles],
)<fig:tessellation>

== Further reading

- #link("https://learnopengl.com/Getting-started/Coordinate-Systems")[Learn OpenGL - Coordinate Systems], quick overview of different coordinate spaces and projecting between them.
- #link("https://webgpufundamentals.org/")[WebGPU fundamentals], info about WebGPU, the framework this app is built on, aimed more at programmers.
- #link("https://thebookofshaders.com")[The Book of Shaders], in particular its glossary of functions. Really useful when learning fragment shader tricks.
