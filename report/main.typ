// Hyperbolic rendering — the whole report as a PDF: Usage, Guide and Notes.
//
// Build:   typst compile main.typ      (or `typst watch main.typ` while writing)
// The website is built from site.typ instead, see there.
//
// Layout:
//   lib/template.typ     page style + environments (definition, example, point, todo, scan)
//   parts.typ            the parts and their pages (shared with site.typ); add new pages there
//   chapters/NN-*.typ    one file per topic of the notes
//   figures/diagrams.typ CeTZ figures, referenced as `diagrams.<name>`
//   figures/scans/       crops from the original handwritten notes (../Hyperbolic rendering.svgz)

#import "lib/template.typ": *

#show: project.with(
  title: "Hyperbolic Rendering",
  author: "Danielle Voznyy",
  abstract: include "abstract.typ",
)

// Usage, Guide and Notes, in the order and with the pages listed in parts.typ. Each file
// is one page, marked with #page-start so a reference can name the page it points into.
// A tab's overview (see `tabs` in parts.typ) opens its first part, unnumbered.
#let opened = ()
#for (id, part) in parts {
  let overview = if part.tab not in opened { tabs.at(part.tab).overview }
  opened.push(part.tab)
  book-part(id, {
    if overview != none {
      page-start()
      set heading(numbering: none)
      include overview
    }
    for file in part.files {
      page-start()
      include file
    }
  })
}

#heading(numbering: none)[Open questions]
#open-questions()

#bibliography(("references.bib", "references-extra.bib"), title: "References")
