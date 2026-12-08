// Sidebar/chapters definition for both site and pdf

#let tabs = (
  users: (title: "Users", overview: "content/users/overview.typ"),
  technical: (title: "Technical", overview: "content/technical/overview.typ"),
)

#let parts = (
  tutorials: (
    title: "Tutorials",
    tab: "users",
    heading-numbering: "1.1",
    files: (
      "content/users/tutorials/installation.typ",
      "content/users/tutorials/basic-shapes.typ",
      "content/users/tutorials/models.typ",
      "content/users/tutorials/decomposing-isometries.typ",
      "content/users/tutorials/hyperboloid-spacetime.typ",
    ),
  ),
  user-topics: (
    title: "Topics",
    tab: "users",
    heading-numbering: "1.1",
    files: (
      "content/users/topics/applications.typ",
      "content/users/topics/dragging-shapes.typ",
    ),
  ),
  user-ref: (
    title: "Reference guides",
    tab: "users",
    heading-numbering: "1.1",
    files: (
      "content/users/reference/algebra.typ",
      "content/users/reference/tools.typ",
      "content/users/reference/tools/move.typ",
      "content/users/reference/tools/point.typ",
      "content/users/reference/tools/triangle.typ",
      "content/users/reference/tools/transform.typ",
    ),
  ),
  // How the app renders hyperbolic geometry on the GPU.
  topics: (
    title: "Topics in rendering",
    tab: "technical",
    heading-numbering: "1.1",
    files: (
      "content/technical/topics/methods.typ",
      // "content/technical/topics/bg-gpu-rendering.typ",
      "content/technical/topics/hyperboloid-model.typ",
      "content/technical/topics/pixel-coordinates.typ",
      "content/technical/topics/signed-distances.typ",
      "content/technical/topics/bounding-quads.typ",
      // "content/technical/topics/antialiasing.typ",
    ),
  ),
  topics-construction: (
    title: "Topics in construction",
    tab: "technical",
    heading-numbering: "1.1",
    files: (
      "content/technical/topics/construction/interpreter.typ",
    ),
  ),
  reference: (
    title: "Reference guides",
    tab: "technical",
    heading-numbering: "1.1",
    files: (
      "content/technical/reference/notation.typ",
      "content/technical/reference/hyperbolic-plane-models.typ",
      "content/technical/reference/hyperbolic-shapes.typ",
      "content/technical/reference/spaces.typ",
      "content/technical/reference/shaders.typ",
      "content/technical/reference/lorentz-transformations.typ",
    ),
  ),
  howto: (
    title: "How-to guides",
    tab: "technical",
    heading-numbering: "1.1",
    files: (
      "content/technical/howto/build-app.typ",
      "content/technical/howto/profile-shaders.typ",
    ),
  ),
  appendix: (
    title: "Appendix",
    tab: "technical",
    heading-numbering: "1.1",
    files: ("content/technical/appendix/bounding-quad-details.typ",),
  ),
)
