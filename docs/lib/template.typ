// Shared styling and note environments for the hyperbolic rendering notes.
//
// Environments mirror the margin labels of the original handwritten notes:
//   #definition[...]   "def"    (from beautiframe; numbered per chapter, see beautiframe-setup in base())
//   #example[...]      "ex"
//   #remark[...]       "idea" (beautiframe has no #idea; map to the nearest environment it provides)
//   #point[...]        "—"  followed by a sentence (title-like dashes become headings instead)
//   #todo[...]         "check this" / future plans, framed like a remark, collected in #open-questions()

#import "@preview/beautiframe:0.4.6" as bf
#import "math.typ": *
#import "/content/summary.typ": parts, tabs

// In PDF export these are exactly beautiframe's environments. Beautiframe's layout is
// made of paged-only elements, so HTML export renders a labelled div instead (styled by
// lib/web.css). Only the body and an optional `name:` carry over; numbering is PDF-only.
#let env(name, fn) = (..args) => context if target() == "html" {
  let title = args.named().at("name", default: none)
  html.div(class: "env " + name, {
    html.span(class: "env-label", {
      upper(name.first()) + name.slice(1)
      if title != none [ (#title)]
      [.]
    })
    [ ]
    args.pos().last()
  })
} else { fn(..args) }
#let definition = env("definition", bf.definition)
#let example = env("example", bf.example)
#let remark = env("remark", bf.remark)
#let theorem = env("theorem", bf.theorem)
#let lemma = env("lemma", bf.lemma)
#let proposition = env("proposition", bf.proposition)
#let corollary = env("corollary", bf.corollary)
#let proof = env("proof", bf.proof)

#let accent = rgb("#1f4fd1")
#let hyp-green = rgb("#1b8a2f")
#let hyp-red = rgb("#c62828")

// Compile with `--input draft=true` to print each figure's label under it.
#let draft = sys.inputs.at("draft", default: "false") == "true"

// Every figure records (number, label) as <fig-index> metadata, so the current
// numbering can be listed with `python3 tools/figures.py`. Figure numbers shift as
// chapters grow; the labels (`<fig:name>`, named after the diagram or scan) don't.
#let figure-index(it) = context {
  let num = numbering(it.numbering, ..it.counter.get())
  let lbl = if it.has("label") { str(it.label) } else { none }
  [#metadata((number: num, label: lbl, page: here().page()))<fig-index>]
  if draft {
    align(center, text(size: 7.5pt, fill: hyp-red, raw(if lbl == none { "unlabelled" } else { "<" + lbl + ">" })))
  }
}

// A "page" is one file listed in summary.typ: a chapter, a tutorial, a tool's manual. Both
// builds mark where each one starts (main.typ around its includes, `web-page` in lib/web.typ),
// which is what lets a reference print the name of the page it points into.
#let page-start(..info) = [#metadata(info.named())<page-start>]

// The title of the page a location sits on: the first heading between that page's marker
// and the next one. `none` before the first marker (the title block and its abstract).
#let page-title(loc) = {
  let all = query(<page-start>)
  let before = query(selector(<page-start>).before(loc))
  if before.len() == 0 { return none }
  let sel = selector(heading).after(before.last().location())
  if before.len() < all.len() { sel = sel.before(all.at(before.len()).location()) }
  let headings = query(sel)
  if headings.len() == 0 { none } else { headings.first().body }
}

// Rules shared by the PDF (main.typ) and the website (site.typ): numbering, environments
// and figures. Anything about pages, fonts or the title block lives in `project` below.
#let base(body) = {
  set heading(numbering: "1.1")
  // A reference to a heading reads as the title of the page it's on, linked:
  // `@guide-models` prints "Models of the plane". Pages are the unit a reader navigates
  // (one sidebar entry, one HTML file), so the title locates them better than a number
  // like "Section 2.1", which also has to say which part's numbering it belongs to.
  // `@label[Other words]` still overrides the text. Figures and citations are unaffected.
  show ref: it => {
    let target = it.element
    if target == none or target.func() != heading { return it }
    let text = if it.supplement not in (auto, none) { it.supplement } else {
      let title = page-title(target.location())
      if title == none { target.body } else { title }
    }
    link(target.location(), "§ " + text)
  }
  // Environments are numbered per chapter ("Definition 1.2") and restart at each level-1
  // heading. Vertical gaps are tight so consecutive definitions/examples sit close together.
  bf.beautiframe-setup(
    definition-label: "Def",
    example-label: "Ex",
    link-to-section: true,
    counter-reset: "section",
    definition-above: 0.3em,
    definition-below: 0.25em,
    example-above: 0.3em,
    example-below: 0.25em,
    theorem-above: 0.3em,
    theorem-below: 0.25em,
    lemma-above: 0.3em,
    lemma-below: 0.25em,
    proposition-above: 0.3em,
    proposition-below: 0.25em,
    corollary-above: 0.3em,
    corollary-below: 0.25em,
    remark-above: 0.3em,
    remark-below: 0.25em,
  )
  set math.equation(numbering: none)
  // Figures are numbered per chapter ("Figure 4.2", "Figure C.1" in Usage) and always show
  // their number, even without a caption. The chapter part is formatted like the chapter's
  // own heading. See #figure-index above for how numbers map back to sources.
  show figure.where(kind: image): set figure(
    gap: 0.8em,
    caption: [],
    numbering: n => {
      let chapter = counter(heading).get().first()
      let h = query(selector(heading.where(level: 1)).before(here()))
      let pattern = if h.len() > 0 and h.last().numbering != none { h.last().numbering } else { "1" }
      numbering(pattern, chapter) + "." + str(n)
    },
  )
  show heading.where(level: 1): it => {
    counter(figure.where(kind: image)).update(0)
    it
  }
  // HTML export has no grid: render cells as a wrapping flex row.
  show grid: it => if target() == "html" {
    html.elem(
      "div",
      attrs: (class: "grid"),
      it.children.map(c => html.elem("div", if c.func() == grid.cell { c.body } else { c })).join(),
    )
  } else { it }
  show figure.where(kind: image): it => if target() == "html" {
    // HTML export: lay the canvas out as a frame and emit it as inline SVG.
    html.elem("figure", attrs: (id: if it.has("label") { str(it.label) } else { none }), {
      html.frame(it.body)
      html.elem("figcaption", {
        [#it.supplement #context it.counter.display(it.numbering)]
        if it.caption != none and it.caption.body != [] [: #it.caption.body]
      })
    })
  } else {
    block(breakable: false, {
      it
      figure-index(it)
    })
  }
  body
}

// PDF layout, used by main.typ.
#let project(title: none, author: none, date: none, abstract: none, body) = {
  set document(title: title, author: if author == none { () } else { author })
  set page(
    paper: "a4",
    margin: (x: 2.2cm, y: 2.4cm),
    numbering: "1",
    header: context {
      if here().page() > 1 [
        #set text(size: 8.5pt, fill: luma(110))
        #title #h(1fr) #author
      ]
    },
  )
  set text(font: "New Computer Modern", size: 10.5pt)
  set par(justify: true, leading: 0.65em)
  show: base
  show figure.caption.where(kind: image): it => {
    set text(size: 9pt)
    [#it.supplement #context it.counter.display(it.numbering)]
    if it.body != [] [: #it.body]
  }
  show heading.where(level: 1): it => {
    v(1.2em)
    block(below: 0.9em, {
      set text(size: 15pt)
      it
      v(-0.4em)
      line(length: 100%, stroke: 0.6pt + luma(160))
    })
  }

  align(center, {
    text(size: 20pt, weight: "bold", title)
    if author != none or date != none {
      v(0.3em)
      text(size: 10pt, fill: luma(90), (author, date).filter(x => x != none).join(" · "))
    }
  })
  if abstract != none {
    v(1em)
    align(center, smallcaps[*Abstract*])
    pad(x: 2.5cm, abstract)
  }
  v(1em)
  // Contents grouped by part: each part's outline only covers the headings between its
  // <book-part> marker and the next one.
  text(size: 13pt, weight: "bold")[Contents]
  context {
    let markers = query(<book-part>)
    for (i, m) in markers.enumerate() {
      let target = heading.where(outlined: true).after(m.location())
      if i + 1 < markers.len() { target = target.before(markers.at(i + 1).location()) }
      block(above: 1.2em, below: 0.5em, text(weight: "bold", parts.at(m.value).title))
      outline(title: none, depth: 2, target: target)
    }
  }
  body
}

// One part of the PDF (see summary.typ): starts a new page with the part's title, restarts
// heading numbers, and numbers its headings the part's way.
#let book-part(id, body) = {
  let part = parts.at(id)
  pagebreak(weak: true)
  [#metadata(id)<book-part>]
  block(below: 1.5em, {
    text(size: 22pt, weight: "bold", part.title)
    v(-0.5em)
    line(length: 100%, stroke: 1pt)
  })
  counter(heading).update(0)
  set heading(numbering: part.heading-numbering)
  body
}

// A note entry with a small label in the left margin, like the notebook ruling.
#let labelled(label, body, fill: luma(90)) = grid(
  columns: (2.6em, 1fr),
  column-gutter: 0.8em,
  align(right, text(size: 8.5pt, weight: "bold", fill: fill, smallcaps(label))), body,
)

#let point(body) = context if target() == "html" {
  html.elem("div", attrs: (class: "point"), body)
} else {
  block(above: 0.8em, below: 0.8em, labelled("—", body))
}

// Something still to verify or plan, framed like the other environments ("Todo") and
// unnumbered. Every #todo is listed by #open-questions(). It's a block, so put it after the
// sentence it's about rather than inside it.
#let todo-env = env("future plans", bf.new-env("Future plans", base: "remark", numbered: false, color: accent))
#let todo(..args) = {
  [#metadata(args.pos().last())<todo>]
  todo-env(..args)
}

#let open-questions() = context {
  let items = query(<todo>)
  if items.len() == 0 [_Nothing open._] else {
    // PDF: point at the page. Web: name the page (every HTML document is "page 1"). Using
    // #page-title rather than the last level-1 heading keeps pages that start at `==`
    // (the tool manuals) pointing at themselves instead of at the page above them.
    let where(loc) = if target() == "html" {
      let title = page-title(loc)
      if title == none [here] else { title }
    } else [p. #loc.page()]
    list(..items.map(m => [
      #m.value #if target() == "html" [ — ] else { h(1fr) } #link(m.location(), text(fill: accent, where(m.location())))
    ]))
  }
}

// Fix overline not being supported on web: https://github.com/typst/typst/issues/8509
// This solution was modified with the help of an llm to work for more cases like multiple elements, or in a fraction.
// Drawn with CSS (`.overline` in lib/web.css): Chrome only stretches an `<mo>‾</mo>` accent
// without a `form` attribute, and Typst always adds one (or wraps the text in `<mtext>`).
// The `mpadded` reserves room for the border: Firefox ignores the padding when stacking
// fractions, so a bar in a denominator would land on the fraction rule.
#let overline(body) = context if target() == "html" {
  html.elem("mpadded", attrs: (height: "+0.1em"), html.elem("mrow", attrs: (class: "overline"), body))
} else {
  math.overline(body)
}

#let pagebreak(..args) = context if target() != "html" { std.pagebreak(..args) }

// Web dark mode inverts figures' lightness (see lib/web.css) so ink-on-paper diagrams
// stay readable. Wrap figures whose colours carry meaning to keep them as drawn:
//   #keep-colors[#figure(diagrams.rectified-klein)<fig:rectified-klein>]
#let keep-colors(body) = context if target() == "html" {
  html.div(class: "keep-colors", body)
} else { body }

// Embed a crop of the handwritten notebook as a figure. Label it after the file:
//   #scan("bulge-large.png", width: 30%)<fig:bulge-large>
#let scan(path, width: 50%, caption: []) = figure(
  image("/figures/scans/" + path, width: width),
  caption: caption,
)
