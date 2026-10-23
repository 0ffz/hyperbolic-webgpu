// Hyperbolic rendering — website. One HTML page per chapter, built as a typst bundle.
//
// Build:   typst compile --features html,bundle site.typ site/ --format bundle
// Watch:   typst watch --features html,bundle site.typ site/ --format bundle
//
// The PDF is still built from main.typ. Both share lib/template.typ's `base` rules;
// the web layout is in lib/web.typ and lib/web.css.

#import "lib/web.typ": *

#show: base

// Order sets the page numbers. The page's file name is the chapter's without "NN-".
#let chapters = (
  "chapters/00-notation.typ",
  "chapters/01-gpu-rendering.typ",
  "chapters/02-hyperboloid-model.typ",
  // "chapters/03-points.typ", (empty stub so far)
  "chapters/04-triangles.typ",
  "chapters/05-bounding-quads.typ",
  "chapters/06-signed-distance.typ",
  "chapters/07-lorentz-transformations.typ",
  "chapters/08-rendering-hyperboloid.typ",
  "chapters/09-antialiasing.typ",
)

#title-page(author: site-author)

#for (i, file) in chapters.enumerate() {
  let name = file.split("/").last().split("-").slice(1).join("-").replace(".typ", ".html")
  web-page(name, i + 1, include file)
}

#web-page("open-questions.html", chapters.len() + 1)[
  #heading(numbering: none)[Open questions]
  #open-questions()
]

#web-page("references.html", chapters.len() + 2)[
  #bibliography(("references.bib", "references-extra.bib"), title: "References")
]

#asset("style.css", read("lib/web.css"))
