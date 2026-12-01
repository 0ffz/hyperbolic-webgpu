#import "lib/template.typ": *

#show: project.with(
  title: "Hyperbolic Rendering",
  author: "Danielle Voznyy",
  abstract: include "content/abstract.typ",
)

// Include content based on part.styp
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

#bibliography(("references.bib"), title: "References")
