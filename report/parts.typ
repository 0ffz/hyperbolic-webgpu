// The report's parts and their pages, shared by main.typ (PDF) and site.typ (website).
// Add a new page here and it shows up in both. Each list's order is the reading order.
//
// The heading counter restarts at each part, so the notes keep their chapter numbers.
// Usage is lettered like a book's appendices, which nests nicely for the tool pages
// (C.1 Move, C.2 …): a page starting with `==` sits under the `=` page before it.
// Numbers are for reading order only: a reference to a heading prints the title of the
// page it's on (see the `show ref` rule in lib/template.typ), never "Guide 2.1".

// The website splits the parts into two tabs in the sidebar (the PDF ignores these and
// prints every part in order). Each part names its tab below; the first tab is the one
// shown on the title page.
#let tabs = (
  users: "Users",
  developers: "Developers",
)

#let parts = (
  // introduction: (
  //   title: "Introduction",
  //   tab: "users",
  //   heading-numbering: "1.1",
  //   files: ("intro.typ",),
  // ),
  // For students using the app.
  // Exploring hyperbolic geometry with the app, for learners and as a reference for teachers.
  tutorials: (
    title: "Tutorials",
    tab: "users",
    heading-numbering: "1.1",
    files: (
      "chapters/users/tutorials/installation.typ",
      "chapters/users/introduction.typ",
      "chapters/users/tutorials/basic-shapes.typ",
      "chapters/users/tutorials/models.typ",
      "chapters/users/tutorials/decomposing-isometries.typ",
      "chapters/users/tutorials/hyperboloid-spacetime.typ",
    ),
  ),
  user-ref: (
    title: "Reference guides",
    tab: "users",
    heading-numbering: "1.1",
    files: (
      "chapters/users/reference/algebra.typ",
      "chapters/users/reference/tools.typ",
      "chapters/users/reference/tools/move.typ",
      "chapters/users/reference/tools/move-triangle.typ",
      "chapters/users/reference/tools/point.typ",
      "chapters/users/reference/tools/triangle.typ",
      "chapters/users/reference/tools/transform.typ",
    ),
  ),
  reference: (
    title: "Reference guides",
    tab: "developers",
    heading-numbering: "1.1",
    files: (
      "chapters/implementation/reference/notation.typ",
      "chapters/implementation/reference/hyperbolic-plane-models.typ",
      "chapters/implementation/reference/hyperbolic-shapes.typ",
      "chapters/implementation/reference/spaces.typ",
      "chapters/implementation/reference/shaders.typ",
    ),
  ),
  // How the app renders hyperbolic geometry on the GPU.
  notes: (
    title: "Topics",
    tab: "developers",
    heading-numbering: "1.1",
    files: (
      "chapters/implementation/topics/bg-gpu-rendering.typ",
      "chapters/implementation/topics/hyperboloid-model.typ",
      "chapters/implementation/topics/pixel-coordinates.typ",
      "chapters/implementation/topics/signed-distances.typ",
      "chapters/implementation/topics/optimal-quads.typ",
      "chapters/implementation/topics/lorentz-transformations.typ",
    ),
  ),
)
