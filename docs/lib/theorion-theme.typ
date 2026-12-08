// Theorion "cosmos" (theme) for these notes, ported from theorion's cosmos/rainbow.typ.
// Imported by lib/template.typ like a cosmos: `#import "theorion-theme.typ": *`.
//
// One look in both builds: a thin coloured bar on the left, a light tint, and a run-in label
// ("Theorem 2.1 (Title).") in the frame's colour.
// - PDF: drawn here with `block`.
// - HTML: emits `<div class="env <kind>" style="--env-color: var(--link)">` with an
//   `.env-label` span, and lib/web.css draws it, so dark mode picks the right shade.
//
// Numbering follows the old beautiframe setup: per chapter ("Theorem 2.1", restarting at
// each level-1 heading), one counter per environment type. Corollaries number under the last
// theorem ("Corollary 2.1.1"). Definitions, remarks, notes and proofs are unnumbered.

#import "@preview/theorion:0.6.0": language-aware-start, make-frame, theorion-i18n-map
#import "@preview/theorion:0.6.0": theorion-restate as theorion-restate-core
#import "colors.typ": *

// Colour per frame: the PDF colour and the CSS variable that plays its role on the web.
// `none` is a neutral frame: grey bar and an italic, uncoloured label.
#let link-color = (pdf: accent, css: "--link")
#let green-color = (pdf: hyp-green, css: "--hyp-green")
#let red-color = (pdf: hyp-red, css: "--hyp-red")

// `source`: a citation for the frame, `#definition(source: [@ratcliffe…[§3.1]])[Title][Body]`.
// It's printed after the title ("Definition (Title) [3, §3.1].") but isn't part of it, so
// references and the outline show just "Definition (Title)".
// `restated-from`: location of the original frame when this is a restatement. The prefix
// ("Theorem 2.2") then links back to it; only the prefix, since the title or source may hold
// a citation and links can't nest. Links keep the label's colour (`.env-label a` in web.css).
#let render-fn(
  kind: "",
  color: none,
  tint: 5%,
  source: none,
  restated-from: none,
  prefix: none,
  title: "",
  full-title: auto,
  ..args,
  body,
) = context {
  let full-title = if restated-from == none { full-title } else {
    [#link(restated-from, prefix)#if title not in ("", [], [#""], none) [ (#title)]]
  }
  let full-title = if source == none { full-title } else [#full-title #source]
  if target() == "html" {
    let attrs = if color == none { (class: "env neutral " + kind) } else {
      (class: "env " + kind, style: "--env-color: var(" + color.css + "); --env-tint: " + repr(tint))
    }
    html.div(
      ..attrs,
      {
        if full-title != none {
          html.span(class: "env-label", [#full-title.])
          [ ]
        }
        body
      },
    )
  } else {
    let c = if color == none { rule } else { color.pdf }
    let label = if full-title == none { none } else if color == none { emph[#full-title.] } else {
      text(fill: c, weight: "semibold")[#full-title.]
    }
    block(
      stroke: language-aware-start(1.5pt + c),
      fill: c.transparentize(if color == none { 90% } else { 100% - tint }),
      inset: (x: 0.7em, y: 0.5em),
      width: 100%,
      above: 0.8em,
      below: 0.8em,
      ..args,
      if label == none { body } else [#label #body],
    )
  }
}

// `#definition(name: [...])[...]` (beautiframe's spelling) still works: `name` becomes the
// title. Theorion's own forms are `#definition[Title][Body]` and `title: [...]`.
#let named(frame) = (name: none, ..args) => if name == none { frame(..args) } else {
  frame(title: name, ..args)
}

#let frame(identifier, supplement, color, ..args) = {
  let options = (inherited-levels: 1, render: render-fn.with(kind: identifier, color: color)) + args.named()
  let (counter, box, frame, show-frame) = make-frame(identifier, supplement, ..options)
  (counter, named(box), named(frame), show-frame)
}

// Results
#let (theorem-counter, theorem-box, theorem, show-theorem) = frame(
  "theorem",
  theorion-i18n-map.at("theorem"),
  red-color,
)
#let (lemma-counter, lemma-box, lemma, show-lemma) = frame("lemma", theorion-i18n-map.at("lemma"), red-color)
#let (corollary-counter, corollary-box, corollary, show-corollary) = frame(
  "corollary",
  theorion-i18n-map.at("corollary"),
  red-color,
  inherited-from: theorem-counter,
  inherited-levels: 0,
)
#let (proposition-counter, proposition-box, proposition, show-proposition) = frame(
  "proposition",
  theorion-i18n-map.at("proposition"),
  red-color,
)
#let (property-counter, property-box, property, show-property) = frame(
  "property",
  theorion-i18n-map.at("property"),
  red-color,
)
#let (conjecture-counter, conjecture-box, conjecture, show-conjecture) = frame(
  "conjecture",
  theorion-i18n-map.at("conjecture"),
  red-color,
)

// Definitions and foundations
// Definitions are unnumbered: they're referred to by name ("Definition (Lorentzian inner product)").
#let (definition-counter, definition-box, _definition, show-definition) = frame(
  "definition",
  theorion-i18n-map.at("definition"),
  link-color,
)
#let definition = definition-box
#let (axiom-counter, axiom-box, axiom, show-axiom) = frame("axiom", theorion-i18n-map.at("axiom"), link-color)
#let (postulate-counter, postulate-box, postulate, show-postulate) = frame(
  "postulate",
  theorion-i18n-map.at("postulate"),
  link-color,
)
#let (assumption-counter, assumption-box, assumption, show-assumption) = frame(
  "assumption",
  theorion-i18n-map.at("assumption"),
  link-color,
)

// Worked material
#let (example-counter, example-box, example, show-example) = frame(
  "example",
  theorion-i18n-map.at("example"),
  green-color,
)
#let (exercise-counter, exercise-box, exercise, show-exercise) = frame(
  "exercise",
  theorion-i18n-map.at("exercise"),
  green-color,
)
#let (problem-counter, problem-box, problem, show-problem) = frame(
  "problem",
  theorion-i18n-map.at("problem"),
  green-color,
)

// Asides: neutral and unnumbered (`remark` is the "idea" margin label in the notebook).
#let (remark-counter, remark-box, _remark, show-remark) = frame("remark", theorion-i18n-map.at("remark"), none)
#let remark = remark-box
#let (note-counter, note-box, _note, show-note) = frame("note", theorion-i18n-map.at("note"), none)
#let note = note-box
// A note's frame without the "Note." label, for summaries like a model's properties.
// A plain block like `proof`, so it isn't numbered, referenced or restated.
#let plain-note(body) = render-fn(kind: "note", full-title: none, body)
#let case(number) = underline(emph[Case #number])

// "Future plans" frames behind #todo in lib/template.typ: unnumbered, in the link colour
// with a stronger tint so they stand out.
#let (future-counter, future-box, _future, show-future) = make-frame(
  "future",
  "Future plans",
  render: render-fn.with(kind: "future", color: link-color, tint: 12%),
)
#let future = named(future-box)

// Proofs aren't referenced or restated, so they're a plain block rather than a theorion
// frame (a figure). The QED square sits at the end of the last line.
#let proof(name: none, title: none, body) = {
  let title = if title != none { title } else { name }
  render-fn(
    kind: "proof",
    full-title: if title == none [Proof] else [Proof (#title)],
    [#body #context if target() != "html" { h(1fr) } $square$],
  )
}

// Restatements link back to the original frame (see `restated-from` in render-fn).
#let theorion-restate(filter: it => true, render: it => it.render) = theorion-restate-core(
  filter: filter,
  // Theorion doesn't pass a frame's extra arguments (like `source`) on to a restatement.
  render: it => render(it).with(..it.args.named(), restated-from: it.el.location()),
)

/// All show rules for the frames above. Apply once, in `base` (lib/template.typ).
#let show-theorion(body) = {
  show: show-theorem
  show: show-lemma
  show: show-corollary
  show: show-proposition
  show: show-property
  show: show-conjecture
  show: show-definition
  show: show-axiom
  show: show-postulate
  show: show-assumption
  show: show-example
  show: show-exercise
  show: show-problem
  show: show-remark
  show: show-note
  show: show-future
  body
}
