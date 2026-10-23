// Website shell for site.typ: one HTML document per chapter, laid out like pages of the
// PDF (running header, page number in the footer) with a contents sidebar.
//
// Every page starts with a <web-page> marker holding its page number and path. The
// sidebar, prev/next links and <title> come from querying those markers together with
// the first heading on each page, so chapters don't need to know about the site.

#import "template.typ": *

#let site-title = "Hyperbolic Rendering"
#let site-author = "Danielle Voznyy"

// Every page as (number, path, heading), where heading is the first heading on the page
// (none for the title page). Typst orders locations across a bundle's documents in
// source order, so "headings after this marker, before the next one" works.
#let pages() = {
  let markers = query(<web-page>)
  markers.enumerate().map(((i, m)) => {
    let sel = selector(heading).after(m.location())
    if i + 1 < markers.len() { sel = sel.before(markers.at(i + 1).location()) }
    let hs = query(sel)
    (..m.value, heading: hs.at(0, default: none), sections: hs.filter(h => h.level == 2))
  })
}

// Headings' content as a plain string, for <title>.
#let plain(it) = if type(it) == str { it } else if it.has("text") { it.text } else if it.has("children") {
  it.children.map(plain).join()
} else if it.has("body") { plain(it.body) } else if it == [ ] { " " } else { "" }

#let heading-number(h) = if h.numbering != none {
  numbering(h.numbering, ..counter(heading).at(h.location()))
}

// A contents line like the PDF outline: number, title, dotted leader, page number.
#let toc-entry(h, number, current: false) = html.elem("li", attrs: if current { (class: "current") } else { (:) },
  link(h.location(), {
    let num = heading-number(h)
    if num != none { html.span(class: "num", num) }
    html.span(class: "title", h.body)
    html.span(class: "leader")
    html.span(class: "page", str(number))
  }),
)

// One line per page; on the current page its sections are listed underneath.
#let contents(current: none) = context html.ol(class: "toc", for p in pages() {
  if p.heading == none { continue }
  let here = p.number == current
  toc-entry(p.heading, p.number, current: here)
  let subs = p.sections.filter(s => s != p.heading)
  if here and subs.len() > 0 {
    html.li(html.ol(subs.map(s => toc-entry(s, p.number)).join()))
  }
})

#let page-link(p, rel) = html.a(href: p.path, rel: rel, class: rel, {
  html.span(class: "dir", if rel == "prev" [← Previous] else [Next →])
  html.span(if p.heading == none [Contents] else { p.heading.body })
})

// One page of the site. `number` is its page number, 0 for the title page.
#let web-page(path, number, body) = document(path, html.html(lang: "en", {
  html.head({
    html.meta(charset: "utf-8")
    html.meta(name: "viewport", content: "width=device-width, initial-scale=1")
    context {
      let p = pages().find(p => p.number == number)
      html.title(if p.heading == none { site-title } else { plain(p.heading.body) + " · " + site-title })
    }
    html.link(rel: "preconnect", href: "https://fonts.googleapis.com")
    html.link(rel: "stylesheet", href: "https://fonts.googleapis.com/css2?family=STIX+Two+Text:ital,wght@0,400..700;1,400..700&display=swap")
    html.link(rel: "stylesheet", href: "style.css")
  })
  html.body({
    [#metadata((number: number, path: path))<web-page>]
    html.nav(class: "sidebar", {
      html.a(href: "index.html", class: "site-title", site-title)
      contents(current: number)
    })
    html.main(class: "sheet", {
      html.header(class: "running-head", {
        html.span(site-title)
        html.span(site-author)
      })
      html.article(body)
      html.footer(class: "running-foot", {
        context {
          let all = pages()
          let i = all.position(p => p.number == number)
          html.div(class: "pager", {
            if i > 0 { page-link(all.at(i - 1), "prev") }
            if i + 1 < all.len() { page-link(all.at(i + 1), "next") }
          })
        }
        if number > 0 { html.div(class: "folio", str(number)) }
      })
    })
  })
}))

// The title page: title block and the full contents, like the start of the PDF.
#let title-page(author: none, date: none) = web-page("index.html", 0, html.div(class: "title-page", {
  html.h1(site-title)
  html.p(class: "byline", (author, date).filter(x => x != none).join(" · "))
  html.section(class: "contents", {
    html.h2[Contents]
    contents()
  })
}))
