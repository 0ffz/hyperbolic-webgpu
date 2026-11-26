// The report's parts and their pages, shared by main.typ (PDF) and site.typ (website).
// Add a new page here and it shows up in both. Each list's order is the reading order.
//
// The heading counter restarts at each part, so the notes keep their chapter numbers.
// Usage is lettered like a book's appendices, which nests nicely for the tool pages
// (C.1 Move, C.2 …): a page starting with `==` sits under the `=` page before it.
// `supplement` is the word a reference to the part's headings prints, so `@guide-disk`
// reads "Guide 2.1" and can't be mistaken for the notes' Section 2.1.

#let parts = (
  introduction: (
    title: "Introduction",
    heading-numbering: "1.1",
    supplement: [Intro],
    files: ("intro.typ",),
  ),
  // For students using the app.
  usage: (
    title: "Usage",
    heading-numbering: "A.1",
    supplement: [Usage §],
    files: (
      "usage/overview.typ",
      "usage/installation.typ",
      "usage/interface.typ",
      "usage/tools.typ",
      "usage/tools/move.typ",
      "usage/tools/move-triangle.typ",
      "usage/tools/point.typ",
      "usage/tools/triangle.typ",
      "usage/tools/transform.typ",
      "usage/algebra.typ",
    ),
  ),
  // Exploring hyperbolic geometry with the app, for learners and as a reference for teachers.
  guide: (
    title: "The Hyperbolic Plane",
    heading-numbering: "1.1",
    supplement: [Materials §],
    files: (
      "guide/introduction.typ",
      "guide/models.typ",
      "guide/hyperboloid-spacetime.typ",
    ),
  ),
  // How the app renders hyperbolic geometry on the GPU.
  notes: (
    title: "Notes",
    heading-numbering: "1.1",
    supplement: [Section §],
    files: (
      "chapters/00-notation.typ",
      "chapters/01-gpu-rendering.typ",
      "chapters/02-hyperboloid-model.typ",
      // "chapters/03-points.typ", (empty stub so far)
      "chapters/04-triangles.typ",
      "chapters/05-bounding-quads.typ",
      "chapters/06-signed-distance.typ",
      "chapters/shapes.typ",
      "chapters/07-lorentz-transformations.typ",
      "chapters/08-rendering-hyperboloid.typ",
      "chapters/09-antialiasing.typ",
    ),
  ),
)
