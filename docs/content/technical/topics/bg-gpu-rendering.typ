#import "/lib/template.typ": *
#import "/figures/diagrams.typ"

// Explanation, goal is to help someone get a bit of background on why we need the GPU in the first place, how it works, and how the project uses it.

= Background on GPU rendering <topic:gpu-rendering>

This application makes heavy use of GPU shaders for rendering hyperbolic shapes in real-time. We can calculate the signed distance to a hyperbolic shape at any pixel and use this information to draw the shape when we're inside it. We explain how to derive such SDFs in @topic:sdfs, but to do this efficiently for each pixel _every frame_, we need to use the GPU.

#definition[A *vertex* is a list of properties in $RR^n$.]
#example[Let $V_a$ have $("color" in RR^4, "position" in RR^2)$.]

#definition[
  A *vertex shader* is a function $f: V_a -> V_b$ that maps a vertex to another vertex.
]

#definition[
  A *fragment shader* is a function $f: V -> RR^4$ that outputs a color at a vertex.
]

== Interpolation

The GPU interpolates vertices in triangles for each pixel on screen using an affine
transformation.


#example[
  Let $V$ have $"pos" in RR^2$, $u in RR$.

  #figure(
    diagrams.interpolation,
    caption: [Fragment samples are taken along the plane of the shaded region.],
  )<fig:interpolation>
]

== Normalized Device Coordinates (NDC)

Positions are passed into the fragment shader in NDC, arranged as $[-1, 1]^2$ like so:

#figure(
  diagrams.screen-space,
  caption: [The fragment shader is evaluated at each pixel inside the shaded region.],
)<fig:screen-space>

== Tesselation <def:tessellation>

Throughout this project we'll also use a common idea in computer graphics called #link("https://en.wikipedia.org/wiki/Tessellation_(computer_graphics)")[tesselation].
This is the process of dividing a shape into connected triangles.
These do not need to be aligned to any axes but in general for optimal rendering we want to minimize both the number of triangles per shape, as well as the number of pixels (i.e. area in NDC) they cover.

#figure(
  diagrams.tessellation,
  caption: [An arbitrary polygon split into triangles],
)<fig:tessellation>

== Putting it together: Rendering circles

Suppose we wish to set up shaders that render a circle on the screen.
Our GPU speaks in triangles, even for a point we must send some tesselation and decide which pixels to keep to render a point.
To simplify things a little, we actually benefit from using a single tesselation for all our hyperbolic shapes, in particular a *quad*, composed of two triangles aligned to the x and y axes like so:

#figure(
  diagrams.quad,
  caption: [A quad made of two triangles, with the #text(fill: accent)[_uv_] parameter at each vertex.],
)<fig:quad>


#let uv = $mono("uv")$

Our vertex shader outputs a list of vertices arranged in this shape, in particular it outputs 6 vertices, forming two triangles.
It also assigns each vertex a $uv$ parameter that goes over $[0,1] times [0,1]$.
Notice, this effectively gives us local coordinates, as the GPU will interpolate the uv parameter between vertices.

Next, we calculate the distance of each pixel to the center point at $(0.5, 0.5)$ in our fragment shader.
We can discard pixels greater than $0.5 uv$ units from the center to render our circle:

#grid(
  columns: (auto, 1fr),
  column-gutter: 1.2em,
  align: horizon,
  [#figure(diagrams.quad-discard, caption: [Pixels outside the circle are discarded.])<fig:quad-discard>],
  [
    The GPU interpolates #text(fill: accent)[$uv$] from the corners, so each pixel gets its own
    value. For the pixel #text(fill: hyp-red, $P$) with $#text(fill: accent, $"uv"$) = (0.95, 0.15)$:
    $
      #text(fill: hyp-red, $d$) & = norm(#text(fill: accent, $uv$) - (0.5, 0.5)) \
                                & = sqrt(0.45^2 + 0.35^2) approx 0.57 > 1/2,
    $
    so #text(fill: hyp-red, $P$) is discarded.
  ],
)

== Further reading

- #link("https://learnopengl.com/Getting-started/Coordinate-Systems")[Learn OpenGL - Coordinate Systems], quick overview of different coordinate spaces and projecting between them.
- #link("https://webgpufundamentals.org/")[WebGPU fundamentals], info about WebGPU, the framework this app is built on, aimed more at programmers.
- #link("https://thebookofshaders.com")[The Book of Shaders], in particular its glossary of functions. Really useful when learning fragment shader tricks.
