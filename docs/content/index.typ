#import "/lib/template.typ": *

// Website index, not shown in pdf

#let doc-card(href, icon, title, body) = context if target() == "html" {
  html.a(href: href, class: "doc-card", {
    html.span(class: "doc-card-title", {
      html.span(class: "doc-card-icon", icon)
      title
    })
    html.span(class: "doc-card-body", body)
  })
} else {
  link(href)[#icon *#title*: #body]
}

An application for creating constructions in the hyperbolic plane. Supports various projections of the plane, interactive tools, and custom algebra definitions. The user guide contains hands-on tutorials, explanations of concepts in the hyperbolic plane meant to help guide someone through concepts in non-euclidean geometry.

#html.div(class: "doc-cards", {
  doc-card(
    "users/index.html",
    sym.floral,
    [User guide],
    [Materials for using the application and learning about hyperbolic space.],
  )
  doc-card(
    "developers/index.html",
    sym.integral,
    [Technical docs],
    [Deeper dive into the math needed to render and construct hyperbolic shapes.],
  )
})
