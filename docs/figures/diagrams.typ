// CeTZ redraws of the hand-drawn sketches.
#import "@preview/cetz:0.5.2": canvas, draw
#import "/lib/template.typ": accent, ball, hyp-green, hyp-red, lorentz
#import "/figures/prerendered.typ": prerendered

// Interpolating an attribute u over a triangle with positions in R^2.
#let interpolation = canvas(length: 1cm, {
  import draw: *
  set-style(stroke: 0.7pt)
  let o = (0, 0)
  // Oblique axes: pos.x to the right, pos.y toward the viewer, u up.
  line(o, (4.2, -0.5), mark: (end: ">"), name: "x")
  line(o, (-1.4, -0.9), mark: (end: ">"), name: "y")
  line(o, (0, 2.6), mark: (end: ">"), name: "u")
  content("x.end", $"pos".x$, anchor: "west", padding: 0.1)
  content("y.end", $"pos".y$, anchor: "east", padding: 0.1)
  content("u.end", $u$, anchor: "south", padding: 0.1)

  // Triangle base in the plane, and the lifted triangle (u values at vertices).
  let a = (0.4, 0.3)
  let b = (2.6, 0.9)
  let c = (3.4, 0.0)
  let a2 = (0.4, 0.5)
  let b2 = (2.6, 2.6)
  let c2 = (3.4, 1.4)
  line(a, b, c, close: true, stroke: (paint: luma(140), dash: "dashed"))
  line(a2, b2, c2, close: true, fill: accent.lighten(80%))
  for (p, q) in ((a, a2), (b, b2), (c, c2)) {
    line(p, q, stroke: (dash: "dotted"))
  }
})

// Screen space with the triangle being rasterised.
#let screen-space = canvas(length: 1cm, {
  import draw: *
  set-style(stroke: 0.7pt)
  rect((0, 0), (3.2, 2.6))
  content((0, 2.6), $(-1, -1)$, anchor: "south-east", padding: 0.08)
  content((3.2, 2.6), $(1, -1)$, anchor: "south-west", padding: 0.08)
  content((0, 0), $(-1, 1)$, anchor: "north-east", padding: 0.08)
  content((3.2, 0), $(1, 1)$, anchor: "north-west", padding: 0.08)
  line((0.9, 1.0), (1.8, 2.1), (1.8, 1.0), close: true, fill: accent.lighten(80%))
})

// A quad made of two triangles, with the uv parameter at each vertex.
#let quad = canvas(length: 3cm, {
  import draw: *
  set-style(stroke: 0.7pt)
  line((0, 0), (1, 0), (1, 1), close: true, fill: accent.lighten(80%))
  line((0, 0), (1, 1), (0, 1), close: true, fill: accent.lighten(90%))
  for (p, anc) in (((0, 0), "north-east"), ((1, 0), "north-west"),
                   ((1, 1), "south-west"), ((0, 1), "south-east")) {
    circle(p, radius: 0.015, fill: black)
    content(p, text(fill: accent, $(#p.at(0), #p.at(1))$), anchor: anc, padding: 0.04)
  }
})

// Rasterising a quad: pixels whose uv lies more than 1/2 from (1/2, 1/2) are discarded.
// The pixel P is worked through in the text.
#let quad-discard = canvas(length: 4cm, {
  import draw: *
  set-style(stroke: 0.7pt)
  let n = 10
  let s = 1 / n
  let M = (0.5, 0.5)
  let P = (0.95, 0.15)
  for i in range(n) {
    for j in range(n) {
      let (x, y) = ((i + 0.5) * s, (j + 0.5) * s)
      let inside = calc.sqrt(calc.pow(x - 0.5, 2) + calc.pow(y - 0.5, 2)) <= 0.5
      rect((i * s, j * s), ((i + 1) * s, (j + 1) * s),
           fill: if inside { accent.lighten(65%) } else { luma(245) },
           stroke: luma(200) + 0.4pt)
      if not inside {
        let m = 0.3 * s
        line((x - m, y - m), (x + m, y + m), stroke: luma(170) + 0.4pt)
        line((x - m, y + m), (x + m, y - m), stroke: luma(170) + 0.4pt)
      }
    }
  }
  rect((0, 0), (1, 1))
  line((0, 0), (1, 1), stroke: luma(120) + 0.5pt)
  circle(M, radius: 0.5, stroke: (paint: accent, dash: "dashed"))
  for (p, anc) in (((0, 0), "north-east"), ((1, 0), "north-west"),
                   ((1, 1), "south-west"), ((0, 1), "south-east")) {
    content(p, text(fill: accent, size: 0.85em, $(#p.at(0), #p.at(1))$), anchor: anc, padding: 0.03)
  }
  // Distance from the centre to P.
  rect((0.9, 0.1), (1, 0.2), stroke: hyp-red + 1pt)
  line(M, P, stroke: hyp-red + 0.9pt)
  circle(M, radius: 0.012, fill: black)
  content(M, $(1/2, 1/2)$, anchor: "south-east", padding: 0.03)
  circle(P, radius: 0.012, fill: hyp-red, stroke: none)
  content(P, text(fill: hyp-red, $P$), anchor: "west", padding: 0.07)
  content((0.74, 0.36), text(fill: hyp-red, $d$), anchor: "south-west", padding: 0.01)
})

// Normals of the planes through the origin that cut out each side of the triangle.
#let triangle-normals = canvas(length: 1.25cm, {
  import draw: *
  set-style(stroke: 0.7pt)
  // Upper sheet of the hyperboloid, seen side-on.
  let sheet = range(-20, 21).map(i => {
    let x = i / 10
    (x, calc.sqrt(x * x + 1))
  })
  line(..sheet)
  line((-2.6, 0.0), (2.6, 0.0), stroke: luma(120))
  let O = (0, 0)
  let A = (-1.3, calc.sqrt(2.69))
  let B = (1.1, calc.sqrt(2.21))
  let C = (-0.3, 1.0)
  // Geodesic triangle (red) and the cut by the A,B plane (green).
  bezier(A, B, (-0.1, 1.15), stroke: hyp-green + 0.9pt)
  line(A, C, B, stroke: hyp-red + 0.9pt)
  line(A, B, stroke: hyp-red + 0.9pt)
  line(O, A, stroke: accent)
  line(O, B, stroke: accent)
  line(O, (1.3, 0.75), stroke: hyp-green + 1pt, mark: (end: ">"))
  content((1.35, 0.6), text(fill: hyp-green, $arrow(n)_1 = A times B$), anchor: "west")
  for (p, l, anc) in ((A, $A$, "east"), (B, $B$, "west"), (C, $C$, "north")) {
    circle(p, radius: 0.04, fill: black)
    content(p, l, anchor: anc, padding: 0.18)
  }
})

// Sign test: Q is inside the blue bounding quad, so the fragment shader runs for it, but it
// lies on the positive side of n3 only, so it is outside the triangle and discarded (red).
// Each normal is drawn as an arrow from the middle of its side toward the triangle's centre.
#let sign-test = canvas(length: 1.6cm, {
  import draw: *
  set-style(stroke: 0.7pt)
  let A = (0, 1.6)
  let B = (2.2, 1.5)
  let C = (1.2, 0)
  let G = ((A.at(0) + B.at(0) + C.at(0)) / 3, (A.at(1) + B.at(1) + C.at(1)) / 3)
  // Quad (two triangles) around the vertices.
  let blue = (paint: accent, dash: "dashed", thickness: 0.7pt)
  rect((0, 0), (2.2, 1.6), stroke: blue)
  line((0, 1.6), (2.2, 0), stroke: blue)
  // Sides bow toward the centre; each control point is pulled in from the chord's midpoint.
  let sides = (
    (A, B, (1.1, 1.15), hyp-green, $arrow(n)_1$, (0.25, 0.17)),
    (B, C, (1.45, 0.65), hyp-green, $arrow(n)_2$, (-0.22, -0.1)),
    (C, A, (0.45, 0.55), hyp-red, $arrow(n)_3$, (0.25, 0.17)),
  )
  for (p, q, k, col, l, (along, across)) in sides {
    bezier(p, q, k, stroke: 0.9pt)
    // Midpoint of the quadratic Bézier, and an arrow of length 0.4 toward G.
    let m = range(2).map(i => 0.25 * p.at(i) + 0.5 * k.at(i) + 0.25 * q.at(i))
    let d = calc.sqrt(calc.pow(G.at(0) - m.at(0), 2) + calc.pow(G.at(1) - m.at(1), 2))
    let tip = range(2).map(i => m.at(i) + 0.4 * (G.at(i) - m.at(i)) / d)
    line(m, tip, stroke: col + 0.9pt, mark: (end: ">", fill: col, scale: 0.7))
    // Label offset `along` the arrow and `across` it, placed clear of the quad's diagonal.
    let u = ((G.at(0) - m.at(0)) / d, (G.at(1) - m.at(1)) / d)
    content((m.at(0) + along * u.at(0) - across * u.at(1), m.at(1) + along * u.at(1) + across * u.at(0)),
            text(fill: col, l))
  }
  let Q = (0.28, 0.32)
  circle(Q, radius: 0.04, fill: hyp-red, stroke: hyp-red)
  content(Q, text(fill: hyp-red, $Q$), anchor: "west", padding: 0.07)
})

// Hyperboloid model: two points A, B and the geodesic segment between them, projected
// through (0, 0, -1) onto the Poincaré disk at t = 0. Everything is computed from the
// actual geometry and drawn with an orthographic view tilted slightly from above.
#let hyperboloid = canvas(length: 1.3cm, {
  import draw: *
  set-style(stroke: 0.6pt)
  let s = 0.42 // sine of the view tilt
  let c = calc.sqrt(1 - s * s)
  let P(p) = (p.at(0), p.at(2) * c + p.at(1) * s) // (x, y, t) -> canvas
  let lift(x, y) = (x, y, calc.sqrt(1 + x * x + y * y))
  let proj(p) = (p.at(0) / (1 + p.at(2)), p.at(1) / (1 + p.at(2)), 0)
  let samples(n, a, b) = range(n + 1).map(i => a + (b - a) * i / n)

  let R = 2.0 // radius of the sheet's rim
  let tR = calc.sqrt(1 + R * R)
  let S = (0, 0, -1)
  let O = (0, 0, 0)

  // Asymptotic cone t = r (its two silhouette generators) and the t axis.
  let sn = -s / c
  for cs in (1, -1).map(k => k * calc.sqrt(1 - sn * sn)) {
    line(P(O), P((2.5 * cs, 2.5 * sn, 2.5)), stroke: 0.4pt + luma(130))
  }
  let top = (0, c * tR + s * R + 0.25) // just above the far rim
  line(P(S), top, stroke: 0.4pt + luma(90))
  content(top, $t$, anchor: "south", padding: 0.06)

  // Upper sheet: lower silhouette (or the near rim, where the silhouette passes it)
  // closed off by the far half of the rim.
  let lower = samples(60, -R, R).map(X => {
    let r = calc.min(R, calc.sqrt((s * s + c * c * X * X) / (c * c - s * s)))
    (X, c * calc.sqrt(1 + r * r) - s * calc.sqrt(calc.max(0, r * r - X * X)))
  })
  let rim(a, b) = samples(40, a, b).map(th => P((R * calc.cos(th), R * calc.sin(th), tR)))
  line(..lower, ..rim(0, calc.pi), close: true,
    fill: hyp-green.lighten(70%).transparentize(55%), stroke: hyp-green + 0.8pt)
  line(..rim(calc.pi, 2 * calc.pi), stroke: hyp-green + 0.5pt)
  line(P((-0.06, 0, 1)), P((0.06, 0, 1)), stroke: 0.5pt)

  // Poincaré disk.
  circle(P(O), radius: (1, s), fill: luma(225).transparentize(20%), stroke: none)

  // Geodesic through A and B: the plane through A, B and the origin cut with the sheet.
  // Parametrised by arc length, γ(u) = cosh(u) A + sinh(u) W with W the unit tangent at A
  // toward B (Minkowski inner product), so far-out u reaches the disk's boundary.
  let A = lift(-0.3, -0.75)
  let B = lift(-1.5, 0.5)
  let mink(p, q) = p.at(0) * q.at(0) + p.at(1) * q.at(1) - p.at(2) * q.at(2)
  let d = calc.acosh(-mink(A, B)) // hyperbolic distance from A to B
  let W = range(3).map(i => (B.at(i) - calc.cosh(d) * A.at(i)) / calc.sinh(d))
  let geo(u) = range(3).map(i => calc.cosh(u) * A.at(i) + calc.sinh(u) * W.at(i))
  let inside(p) = p.at(0) * p.at(0) + p.at(1) * p.at(1) <= R * R
  let thin = hyp-red.lighten(40%) + 0.6pt
  let bold = hyp-red + 1.2pt
  // On the sheet: clipped at the rim. On the disk: the whole line, boundary to boundary.
  line(..samples(200, -4, 4 + d).map(geo).filter(inside).map(P), stroke: thin)
  line(..samples(40, 0, d).map(geo).map(P), stroke: bold)
  line(..samples(300, -8, 8 + d).map(u => P(proj(geo(u)))), stroke: thin)
  line(..samples(40, 0, d).map(u => P(proj(geo(u)))), stroke: bold)

  // Projection rays from (0, 0, -1) through the disk to A and B.
  for p in (A, B) {
    let q = proj(p)
    let mid = range(3).map(i => (q.at(i) + p.at(i)) / 2)
    line(P(S), P(q), stroke: 0.45pt)
    line(P(q), P(mid), stroke: 0.45pt, mark: (end: ">", fill: black, scale: 0.6))
    line(P(mid), P(p), stroke: 0.45pt)
  }

  // Poincaré disk. (outline)
  circle(P(O), radius: (1, s), fill: none, stroke: 0.6pt)

  let labels = (
    (A, $A$, "north-east"), (B, $B$, "east"),
    (proj(A), $A'$, "north-west"), (proj(B), $B'$, "north-east"),
    (O, $O$, "south-west"), (S, $(0, 0, -1)$, "west"),
  )
  for (p, _, _) in labels {
    circle(P(p), radius: 0.035, fill: black, stroke: none)
  }
  // Labels last, on a pale backing so the lines don't run through them.
  for (p, l, anc) in labels {
    content(P(p), text(size: 8pt, l), anchor: anc, padding: 0.07)
  }
})

// A geodesic segment A–B in the upper half-plane with the top M of its semicircle.
#let uhp-segment = canvas(length: 1cm, {
  import draw: *
  set-style(stroke: 0.7pt)
  let R = 1.2
  let pt(deg) = (R * calc.cos(deg * 1deg), R * calc.sin(deg * 1deg))
  line((-1.6, 0), (1.6, 0), stroke: (dash: "dashed"))
  arc((R, 0), start: 0deg, stop: 180deg, radius: R)
  for (deg, l, anc) in ((125, $A$, "east"), (90, $E$, "south"), (55, $B$, "west")) {
    circle(pt(deg), radius: 0.04, fill: black)
    content(pt(deg), l, anchor: anc, padding: 0.16)
  }
})

// Circle centre C on the real axis through A and B; M is the top of the circle.
#let circle-centre = canvas(length: 1cm, {
  import draw: *
  set-style(stroke: 0.7pt)
  let R = 2.2
  let pt(deg) = (R * calc.cos(deg * 1deg), R * calc.sin(deg * 1deg))
  line((-2.6, 0), (2.6, 0), stroke: (dash: "dashed"))
  arc((R, 0), start: 0deg, stop: 180deg, radius: R)
  line((0, 0), pt(90), stroke: hyp-green + 1pt, name: "r")
  line(pt(140), (0, 0))
  line((0, 0), pt(55))
  content("r.mid", text(fill: hyp-green, $r$), anchor: "east", padding: 0.1)
  for (deg, l, anc, fill) in ((140, $A$, "east", black), (90, $E$, "south", accent), (55, $B$, "west", black)) {
    circle(pt(deg), radius: 0.04, fill: fill, stroke: fill)
    content(pt(deg), text(l, fill: fill), anchor: anc, padding: 0.16)
  }
  circle((0, 0), radius: 0.04, fill: black)
  content((0, 0), $C$, anchor: "north", padding: 0.12)
})

// A concave polygon tessellated into triangles.
#let tessellation = canvas(length: 1cm, {
  import draw: *
  set-style(stroke: 0.7pt)
  let p = ((0, 0), (3, -0.3), (4.2, 1.2), (3, 2.4), (1.8, 1.2), (0.8, 2.6), (-0.6, 1.3))
  let tris = ((6, 0, 1), (6, 1, 4), (4, 1, 2), (4, 2, 3), (4, 6, 5))
  for (i, t) in tris.enumerate() {
    let fill = if calc.even(i) { accent.lighten(80%) } else { accent.lighten(60%) }
    line(..t.map(k => p.at(k)), close: true, fill: fill, stroke: (paint: accent, dash: "dashed"))
  }
  line(..p, close: true, stroke: 1.2pt)
  for q in p { circle(q, radius: 0.06, fill: black) }
})

// A geodesic in the Poincaré disk is a circle (centre p, radius R) orthogonal to the unit
// circle. Orthogonality makes O–E–p a right triangle at the ideal endpoint E, so
// |p|^2 = 1 + R^2, and the lines O–E are tangent to the geodesic circle.
#let disk-geodesic = canvas(length: 2.4cm, {
  import draw: *
  set-style(stroke: 0.7pt)
  let pm = 1.6          // |p|
  let phi = 35deg       // direction of p from the origin
  let R = calc.sqrt(pm * pm - 1)
  let alpha = calc.asin(1 / pm)
  let dir(a) = (calc.cos(a), calc.sin(a))
  let p = (pm * calc.cos(phi), pm * calc.sin(phi))
  let at(a) = (p.at(0) + R * calc.cos(a), p.at(1) + R * calc.sin(a))
  let base = phi + 180deg
  circle((0, 0), radius: 1)
  // full geodesic circle, faint; the arc inside the disk, solid
  circle(p, radius: R, stroke: (paint: luma(190), dash: "dotted"))
  arc(p, start: base - alpha, stop: base + alpha, radius: R,
      anchor: "origin", stroke: accent + 1.1pt)
  let e1 = at(base - alpha)
  let e2 = at(base + alpha)
  // O–E tangent lines, centre p, radii p–E
  line((0, 0), e1, stroke: hyp-green)
  line((0, 0), e2, stroke: hyp-green)
  line(p, e1, stroke: hyp-red)
  line(p, e2, stroke: hyp-red)
  line((0, 0), p, stroke: (dash: "dashed"))
  for (e, anc) in ((e1, "north-east"), (e2, "south-west")) {
    circle(e, radius: 0.025, fill: black)
    content(e, $E$, anchor: anc, padding: 0.1)
  }
  circle((0, 0), radius: 0.025, fill: black)
  content((0, 0), $O$, anchor: "north-east", padding: 0.08)
  circle(p, radius: 0.025, fill: black)
  content(p, $p$, anchor: "west", padding: 0.1)
  content((0.55 * p.at(0), 0.55 * p.at(1)), $|p|$, anchor: "north-west", padding: 0.08)
  content((0.5 * (p.at(0) + e1.at(0)), 0.5 * (p.at(1) + e1.at(1))),
          text(fill: hyp-red, $R$), anchor: "south-east", padding: 0.08)
  content((0.5 * e1.at(0), 0.5 * e1.at(1)), text(fill: hyp-green, $1$), anchor: "east", padding: 0.08)
})

// The arc a–b lies inside the triangle (a, T, b), where T is where the tangents at a and b
// meet. The blue box is the bounding box of {a, b, T}.
#let tangent-bound = canvas(length: 2.4cm, {
  import draw: *
  set-style(stroke: 0.7pt)
  let pm = 1.6
  let phi = 35deg
  let R = calc.sqrt(pm * pm - 1)
  let alpha = calc.asin(1 / pm)
  let p = (pm * calc.cos(phi), pm * calc.sin(phi))
  let at(a) = (p.at(0) + R * calc.cos(a), p.at(1) + R * calc.sin(a))
  let base = phi + 180deg
  let ta = base - 0.8 * alpha
  let tb = base + 0.55 * alpha
  let a = at(ta)
  let b = at(tb)
  let mid = (ta + tb) / 2
  let half = (tb - ta) / 2
  let t = (p.at(0) + R / calc.cos(half) * calc.cos(mid), p.at(1) + R / calc.cos(half) * calc.sin(mid))
  circle((0, 0), radius: 1)
  // bounding box of a, b, T
  let xs = (a.at(0), b.at(0), t.at(0))
  let ys = (a.at(1), b.at(1), t.at(1))
  rect((calc.min(..xs), calc.min(..ys)), (calc.max(..xs), calc.max(..ys)),
       stroke: accent + 0.7pt, fill: accent.lighten(92%))
  line(a, t, b, close: true, stroke: hyp-green + 0.9pt, fill: hyp-green.lighten(85%))
  line(a, b, stroke: (dash: "dashed"))
  arc(p, start: ta, stop: tb, radius: R, anchor: "origin", stroke: black + 1.2pt)
  line(p, a, stroke: (paint: hyp-red, dash: "dotted"))
  line(p, b, stroke: (paint: hyp-red, dash: "dotted"))
  for (pt, l, anc) in ((a, $a$, "east"), (b, $b$, "north"), (t, $T$, "south-west")) {
    circle(pt, radius: 0.025, fill: black)
    content(pt, l, anchor: anc, padding: 0.1)
  }
  circle(p, radius: 0.025, fill: black)
  content(p, $p$, anchor: "west", padding: 0.1)
  circle((0, 0), radius: 0.025, fill: black)
  content((0, 0), $O$, anchor: "north-east", padding: 0.08)
})

// A segment A–B in the Poincaré disk: an arc of the circle with centre P and radius r that
// meets the unit circle at right angles (|P|^2 = 1 + r^2). The tangents at A and B meet at
// T, on the far side of the bulge.
#let disk-tangents = canvas(length: 2.4cm, {
  import draw: *
  set-style(stroke: 0.7pt)
  let P = (1.15, 0.6)
  let r = calc.sqrt(P.at(0) * P.at(0) + P.at(1) * P.at(1) - 1)
  let on(a) = (P.at(0) + r * calc.cos(a), P.at(1) + r * calc.sin(a))
  let lerp(p, q, k) = (p.at(0) + k * (q.at(0) - p.at(0)), p.at(1) + k * (q.at(1) - p.at(1)))
  let unit(p, q) = {
    let d = calc.sqrt(calc.pow(q.at(0) - p.at(0), 2) + calc.pow(q.at(1) - p.at(1), 2))
    ((q.at(0) - p.at(0)) / d, (q.at(1) - p.at(1)) / d)
  }
  let corner(e, u, v, s) = line(
    (e.at(0) + s * u.at(0), e.at(1) + s * u.at(1)),
    (e.at(0) + s * (u.at(0) + v.at(0)), e.at(1) + s * (u.at(1) + v.at(1))),
    (e.at(0) + s * v.at(0), e.at(1) + s * v.at(1)),
    stroke: 0.5pt,
  )
  let base = calc.atan2(-P.at(0), -P.at(1)) // direction from P to the origin
  let alpha = calc.atan(1 / r)              // half the angle the arc spans at P
  let e1 = on(base - alpha)
  let e2 = on(base + alpha)
  let ta = 176deg
  let tb = 248deg
  let A = on(ta)
  let B = on(tb)
  let half = (tb - ta) / 2
  let T = (P.at(0) + r / calc.cos(half) * calc.cos((ta + tb) / 2),
           P.at(1) + r / calc.cos(half) * calc.sin((ta + tb) / 2))

  circle((0, 0), radius: 1)
  arc(P, start: base - alpha, stop: base + alpha, radius: r, anchor: "origin")
  arc(P, start: base - alpha - 35deg, stop: base - alpha, radius: r, anchor: "origin",
      stroke: (dash: "dashed"))
  arc(P, start: base + alpha, stop: base + alpha + 30deg, radius: r, anchor: "origin",
      stroke: (dash: "dashed"))
  for e in (e1, e2) { corner(e, unit(e, (0, 0)), unit(e, P), 0.09) }
  line(A, P, stroke: (dash: "dashed"))
  line(P, B, stroke: (dash: "dashed"))
  line(lerp(A, T, -0.1), lerp(A, T, 1.5), stroke: accent + 0.8pt)
  line(lerp(B, T, -0.15), lerp(B, T, 1.5), stroke: accent + 0.8pt)

  circle((0, 0), radius: 0.025, fill: black)
  for (p, l, anc) in ((A, $A$, "south-east"), (P, $P$, "south-west"), (B, $B$, "north")) {
    circle(p, radius: 0.03, fill: black)
    content(p, l, anchor: anc, padding: 0.08)
  }
  circle(T, radius: 0.03, fill: accent, stroke: accent)
  content(T, text(fill: accent, $T$), anchor: "north-east", padding: 0.08)
  content(lerp(A, P, 0.8), $r$, anchor: "south", padding: 0.06)
})

// The circle (centre P) that a disk segment lies on. The tangent lines ℓ_1 at A and ℓ_2
// at B are at right angles to the radii P–A and P–B, and meet at T.
#let disk-tangent-lines = canvas(length: 1.9cm, {
  import draw: *
  set-style(stroke: 0.7pt)
  let p = (0, 0)
  let R = 1
  let on(a) = (R * calc.cos(a), R * calc.sin(a))
  let lerp(p, q, k) = (p.at(0) + k * (q.at(0) - p.at(0)), p.at(1) + k * (q.at(1) - p.at(1)))
  let unit(p, q) = {
    let d = calc.sqrt(calc.pow(q.at(0) - p.at(0), 2) + calc.pow(q.at(1) - p.at(1), 2))
    ((q.at(0) - p.at(0)) / d, (q.at(1) - p.at(1)) / d)
  }
  let corner(e, u, v, s) = line(
    (e.at(0) + s * u.at(0), e.at(1) + s * u.at(1)),
    (e.at(0) + s * (u.at(0) + v.at(0)), e.at(1) + s * (u.at(1) + v.at(1))),
    (e.at(0) + s * v.at(0), e.at(1) + s * v.at(1)),
    stroke: 0.5pt,
  )
  let ta = 145deg
  let tb = 210deg
  let a = on(ta)
  let b = on(tb)
  let half = (tb - ta) / 2
  let T = (R / calc.cos(half) * calc.cos((ta + tb) / 2), R / calc.cos(half) * calc.sin((ta + tb) / 2))

  circle(p, radius: R)
  line(p, a, stroke: (dash: "dashed"))
  line(p, b, stroke: (dash: "dashed"))
  for e in (a, b) { corner(e, unit(e, p), unit(e, T), 0.09) }
  let t1 = lerp(a, T, 1.7)
  let t2 = lerp(b, T, 1.7)
  line(lerp(a, T, -0.6), t1, stroke: accent + 0.8pt)
  line(lerp(b, T, -0.4), t2, stroke: accent + 0.8pt)
  content(t1, text(fill: accent, $ell_1$), anchor: "north-east", padding: 0.04)
  content(t2, text(fill: accent, $ell_2$), anchor: "south-east", padding: 0.04)

  for (q, l, anc) in ((a, $A$, "south-east"), (b, $B$, "north-east"), (p, $P$, "west"), (T, $T$, "east")) {
    circle(q, radius: 0.03, fill: black)
    content(q, l, anchor: anc, padding: 0.1)
  }
})

// A geodesic triangle in the Poincaré disk (unit circle not drawn), left of the origin.
// Its sides bow toward the origin, so the right side bulges past the blue quad around the
// vertices; the red point is the part of the bulge the quad misses.
#let bulge-small = canvas(length: 2.2cm, {
  import draw: *
  set-style(stroke: 0.9pt)
  // The geodesic through z1 and z2 is the circle through z1, z2 and z1's inverse z1/|z1|^2.
  let circumcentre(a, b, c) = {
    let (ax, ay) = a
    let (bx, by) = b
    let (cx, cy) = c
    let d = 2 * (ax * (by - cy) + bx * (cy - ay) + cx * (ay - by))
    let (a2, b2, c2) = (ax * ax + ay * ay, bx * bx + by * by, cx * cx + cy * cy)
    ((a2 * (by - cy) + b2 * (cy - ay) + c2 * (ay - by)) / d,
     (a2 * (cx - bx) + b2 * (ax - cx) + c2 * (bx - ax)) / d)
  }
  let geodesic(z1, z2, n: 40) = {
    let m = z1.at(0) * z1.at(0) + z1.at(1) * z1.at(1)
    let c = circumcentre(z1, z2, (z1.at(0) / m, z1.at(1) / m))
    let R = calc.sqrt(calc.pow(z1.at(0) - c.at(0), 2) + calc.pow(z1.at(1) - c.at(1), 2))
    let a1 = calc.atan2(z1.at(0) - c.at(0), z1.at(1) - c.at(1))
    let a2 = calc.atan2(z2.at(0) - c.at(0), z2.at(1) - c.at(1))
    let d = a2 - a1
    if d > 180deg { d -= 360deg } else if d < -180deg { d += 360deg } // the arc inside the disk
    range(n + 1).map(i => (c.at(0) + R * calc.cos(a1 + d * i / n), c.at(1) + R * calc.sin(a1 + d * i / n)))
  }
  let L = (-0.95, 0)
  let T = (-0.55, 0.5)
  let B = (-0.55, -0.5)
  let top = geodesic(L, T)
  let right = geodesic(T, B)
  let bottom = geodesic(B, L)

  // Quad (two triangles) around the vertices.
  let blue = (paint: accent, dash: "dashed", thickness: 0.7pt)
  rect((L.at(0), B.at(1)), (T.at(0), T.at(1)), stroke: blue)
  line((L.at(0), B.at(1)), (T.at(0), T.at(1)), stroke: blue)

  for side in (top, right, bottom) { line(..side) }
  for p in (L, T, B, top.at(20), bottom.at(20)) { circle(p, radius: 0.025, fill: black) }

  let X = right.fold(right.at(0), (best, p) => if p.at(0) > best.at(0) { p } else { best })
  circle(X, radius: 0.04, fill: hyp-red, stroke: hyp-red)
  line((X.at(0) + 0.32, X.at(1) + 0.2), (X.at(0) + 0.08, X.at(1) + 0.05),
       stroke: hyp-red + 0.9pt, mark: (end: ">", fill: hyp-red))
})

// A quadrilateral ABCD with all four vertices on a circle.
#let inscribed-quad = canvas(length: 1cm, {
  import draw: *
  set-style(stroke: 0.7pt)
  let R = 1.1
  let pt(deg) = (R * calc.cos(deg * 1deg), R * calc.sin(deg * 1deg))
  circle((0, 0), radius: R)
  let vs = ((100, $A$, "south"), (190, $B$, "east"), (265, $C$, "north"), (10, $D$, "west"))
  line(..vs.map(v => pt(v.at(0))), close: true)
  for (deg, l, anc) in vs {
    circle(pt(deg), radius: 0.04, fill: black)
    content(pt(deg), l, anchor: anc, padding: 0.12)
  }
})

// A quadrilateral that is not inscribed: its opposite angles sum to 190° and 170°.
// The vertices are placed so the interior angles really are 110°, 100°, 80° and 70°.
#let non-inscribed-quad = canvas(length: 1.6cm, {
  import draw: *
  set-style(stroke: 0.7pt)
  let ps = ((0, 0), (0.779, -0.45), (0.232, -1.954), (-1.285, -1.078))
  let angles = ($110 degree$, $100 degree$, $80 degree$, $70 degree$)
  line(..ps, close: true)
  let unit(v) = {
    let n = calc.sqrt(v.at(0) * v.at(0) + v.at(1) * v.at(1))
    (v.at(0) / n, v.at(1) / n)
  }
  for i in range(4) {
    let (vx, vy) = ps.at(i)
    let (px, py) = ps.at(calc.rem(i + 3, 4))
    let (qx, qy) = ps.at(calc.rem(i + 1, 4))
    let u = unit((px - vx, py - vy))
    let w = unit((qx - vx, qy - vy))
    let (bx, by) = unit((u.at(0) + w.at(0), u.at(1) + w.at(1)))
    circle((vx, vy), radius: 0.025, fill: black)
    content((vx + 0.3 * bx, vy + 0.3 * by), text(size: 0.85em, angles.at(i)))
  }
})

// Signed distance field of a rotated rectangle, drawn as bands of equal distance:
// rounded rectangles outside (red), shrunken rectangles inside (blue), clipped to a
// frame, with a colour strip underneath showing the sign of the distance (positive inside).
// Original reference from https://numbersmithy.com/signed-distance-function-to-oriented-2d-boxes/
#let sdf-rectangle = {
  let hw = 1.7 // half extents of the rectangle
  let hh = 1.0
  let step = 0.3
  let out-n = 7
  let in-n = 3
  let red = rgb("#d9573b")
  let blue = rgb("#5ea3c8")
  let pale = rgb("#f4efed")
  // Colour of the band whose outer edge is at distance k*step outside, or inside for k <= 0.
  let out-col(k) = color.mix((red, 100% * k / out-n), (pale, 100% * (1 - k / out-n)))
  let in-col(k) = color.mix((blue, 100% * (k + 1) / (in-n + 1)), (pale, 100% * (1 - (k + 1) / (in-n + 1))))

  let field = canvas(length: 1cm, {
    import draw: *
    group({
      rotate(30deg)
      // Outside bands, largest first so that smaller ones paint over them.
      for k in range(out-n, 0, step: -1) {
        let d = k * step
        rect((-hw - d, -hh - d), (hw + d, hh + d), radius: d, fill: out-col(k), stroke: none)
      }
      // Inside bands, from the boundary inwards.
      for k in range(0, in-n + 1) {
        let d = k * step
        rect((-hw + d, -hh + d), (hw - d, hh - d), fill: in-col(k), stroke: none)
      }
      rect((-hw, -hh), (hw, hh), stroke: 0.8pt + black)
    })
  })

  let strip = canvas(length: 1cm, {
    import draw: *
    let w = 8 / 11
    let n = in-n + 1 + out-n
    // Bands from the farthest outside (left, negative) to the deepest inside (right, positive).
    for j in range(n) {
      let col = if j < out-n { out-col(out-n - j) } else { in-col(j - out-n) }
      rect((j * w, 0), ((j + 1) * w, 0.35), fill: col, stroke: none)
    }
    rect((0, 0), (n * w, 0.35), stroke: 0.5pt)
    let zero = out-n * w
    line((zero, 0), (zero, -0.12), stroke: 0.5pt)
    content((zero, -0.15), $0$, anchor: "north")
    content((0, -0.15), $d < 0$, anchor: "north-west")
    content((n * w, -0.15), $d > 0$, anchor: "north-east")
  })

  stack(
    dir: ttb,
    spacing: 0.9em,
    box(width: 8cm, height: 4.4cm, clip: true, stroke: 0.5pt, align(center + horizon, field)),
    strip,
  )
}

// The rectified {7,3} tiling (heptagons and triangles, vertex figure 3.7.3.7) in the Klein
// model. It is generated rather than drawn: start with a regular {7,3} heptagon on the
// hyperboloid, grow the tiling by reflecting it in its edge planes, and take the *edge
// midpoints* of every heptagon as the corners of the new tiling. Each {7,3} heptagon then
// becomes a heptagon, and each {7,3} vertex becomes a triangle (3 edges meet there).
// `rectified-faces` is model-independent (hyperboloid points); the figures below only differ
// in the projection applied to it.
#let rectified-faces() = {
  // Lorentz form <u, v> = u_x v_x + u_y v_y - u_t v_t, with <P, P> = -1 on the hyperboloid.
  let lor(u, v) = u.at(0) * v.at(0) + u.at(1) * v.at(1) - u.at(2) * v.at(2)
  let add(u, v) = u.zip(v).map(((a, b)) => a + b)
  let scale(s, u) = u.map(a => s * a)
  let on-sheet(u) = scale(1 / calc.sqrt(-lor(u, u)), u)
  let acosh(x) = calc.ln(x + calc.sqrt(x * x - 1))
  let key(u) = u.map(a => str(calc.round(a, digits: 3))).join(",")
  // Reflection in the plane through the origin and the points u, v.
  let reflect-edge(u, v, x) = {
    let c = (
      u.at(1) * v.at(2) - u.at(2) * v.at(1),
      u.at(2) * v.at(0) - u.at(0) * v.at(2),
      u.at(0) * v.at(1) - u.at(1) * v.at(0),
    )
    let n = (c.at(0), c.at(1), -c.at(2)) // Lorentz normal, <n, w> = c . w
    add(x, scale(-2 * (c.at(0) * x.at(0) + c.at(1) * x.at(1) + c.at(2) * x.at(2)) / lor(n, n), n))
  }

  // {7,3}: circumradius R with cosh R = cot(pi/7) cot(pi/3).
  let sides = 7
  let big-r = acosh(1 / (calc.tan(calc.pi / sides) * calc.tan(calc.pi / 3)))
  let heptagon0 = range(sides).map(k => {
    let a = 2 * calc.pi * k / sides
    (calc.sinh(big-r) * calc.cos(a), calc.sinh(big-r) * calc.sin(a), calc.cosh(big-r))
  })
  let centre(face) = on-sheet(face.fold((0, 0, 0), add))

  // Grow the tiling by reflecting across every edge, `depth` times.
  let depth = 4
  let seen = (key(centre(heptagon0)): true)
  let faces = (heptagon0,)
  let frontier = (heptagon0,)
  for _ in range(depth) {
    let next = ()
    for f in frontier {
      for i in range(sides) {
        let u = f.at(i)
        let v = f.at(calc.rem(i + 1, sides))
        let g = f.map(x => reflect-edge(u, v, x))
        let k = key(centre(g))
        if k not in seen {
          seen.insert(k, true)
          next.push(g)
        }
      }
    }
    faces += next
    frontier = next
  }

  // Heptagons: midpoints of each {7,3} heptagon's edges.
  let heptagons = faces.map(f => range(sides).map(i => on-sheet(add(f.at(i), f.at(calc.rem(i + 1, sides))))))
  // Triangles: at each {7,3} vertex V, the midpoints of the two edges in this heptagon, plus
  // the third edge, which leaves V along the line from the centre through V, the same distance.
  let triangles = ()
  let done = (:)
  for f in faces {
    let c = centre(f)
    for i in range(sides) {
      let v = f.at(i)
      let k = key(v)
      if k in done { continue }
      done.insert(k, true)
      let ma = on-sheet(add(v, f.at(calc.rem(i + 1, sides))))
      let mb = on-sheet(add(v, f.at(calc.rem(i + sides - 1, sides))))
      let s = acosh(-lor(v, ma))
      let w = add(c, scale(lor(c, v), v)) // tangent at V pointing at the centre
      let u = scale(-1 / calc.sqrt(lor(w, w)), w)
      let mc = add(scale(calc.cosh(s), v), scale(calc.sinh(s), u))
      triangles.push((ma, mb, mc))
    }
  }

  (heptagons: heptagons, triangles: triangles)
}

// Draws the tiling with `project` mapping a hyperboloid point to the plane. Each edge is
// sampled along its geodesic on the hyperboloid, so the same code gives straight lines in
// the Klein model and circular arcs in the Poincaré disk; `steps` is the samples per edge.
#let draw-rectified(project, steps) = {
  let lor(u, v) = u.at(0) * v.at(0) + u.at(1) * v.at(1) - u.at(2) * v.at(2)
  // Detail below these sizes (in disk radii; the disk is 2.5cm) can't be seen, so faces
  // smaller than `min-size` are skipped and edges that bend less than `flat` are drawn
  // as one straight segment. Near the rim that is most of the tiling.
  let min-size = 0.006 // 0.15mm
  let flat = 0.003 // 0.075mm
  // The point a fraction s along the geodesic from u to v, d = their distance.
  let along(u, v, d, s) = u.zip(v).map(((a, b)) => (calc.sinh((1 - s) * d) * a + calc.sinh(s * d) * b) / calc.sinh(d))
  // Points from u (included) to v (excluded), so consecutive edges chain without repeats.
  let geodesic(u, v) = {
    let (pu, pv) = (project(u), project(v))
    if steps == 1 { return (pu,) }
    let d = calc.ln(-lor(u, v) + calc.sqrt(calc.pow(lor(u, v), 2) - 1))
    // How far the projected edge bows away from its chord, measured at the middle.
    let pm = project(along(u, v, d, 0.5))
    let bow = calc.max(calc.abs(pm.at(0) - (pu.at(0) + pv.at(0)) / 2), calc.abs(pm.at(1) - (pu.at(1) + pv.at(1)) / 2))
    if bow < flat { return (pu,) }
    range(steps).map(k => project(along(u, v, d, k / steps)))
  }
  let outline(face) = range(face.len()).map(i => geodesic(face.at(i), face.at(calc.rem(i + 1, face.len())))).join()
  let visible(face) = {
    let pts = face.map(project)
    let (xs, ys) = (pts.map(p => p.at(0)), pts.map(p => p.at(1)))
    calc.max(calc.max(..xs) - calc.min(..xs), calc.max(..ys) - calc.min(..ys)) >= min-size
  }
  let yellow = rgb("#e0e000")
  let red = rgb("#f5290d")
  canvas(length: 2.5cm, {
    import draw: *
    circle((0, 0), radius: 1, fill: red, stroke: none)
    let faces = rectified-faces()
    for t in faces.triangles.filter(visible) {
      line(..outline(t), close: true, fill: yellow, stroke: none)
    }
    for h in faces.heptagons.filter(visible) {
      line(..outline(h), close: true, fill: none, stroke: 0.3pt + red.darken(30%))
    }
    circle((0, 0), radius: 1, stroke: 0.7pt)
  })
}

// These two are pre-rendered (figures/render.typ): `*-src` draws them, the plain names embed the SVG.
// Klein model: (x, y, t) -> (x / t, y / t). Geodesics are straight.
#let rectified-klein-src() = draw-rectified(u => (u.at(0) / u.at(2), u.at(1) / u.at(2)), 1)
// Poincaré disk: (x, y, t) -> (x, y) / (1 + t). Geodesics are circular arcs.
#let rectified-poincare-src() = draw-rectified(u => (u.at(0) / (1 + u.at(2)), u.at(1) / (1 + u.at(2))), 8)
#let rectified-klein = prerendered("rectified-klein")
#let rectified-poincare = prerendered("rectified-poincare")

// Exact bounds of an arc A–B on a circle with centre P. The four points where the circle
// has a horizontal or vertical tangent are candidates; only those on the arc (E_1, E_2,
// filled) extend the box. The chord A–B is the polar of T, so a candidate is on the arc
// exactly when it lies on T's side of the chord.
#let arc-extremes = canvas(length: 1.5cm, {
  import draw: *
  set-style(stroke: 0.7pt)
  let r = 1
  let on(a) = (r * calc.cos(a), r * calc.sin(a))
  let mid = 165deg // direction from P to O; off the axes on purpose, the circle is arbitrary
  let ta = mid - 55deg
  let tb = mid + 55deg
  let A = on(ta)
  let B = on(tb)
  let E = on(180deg)
  let lerp(p, q, k) = (p.at(0) + k * (q.at(0) - p.at(0)), p.at(1) + k * (q.at(1) - p.at(1)))
  // tight box: A, B and the extreme E_1
  let xs = (A.at(0), B.at(0), E.at(0))
  let ys = (A.at(1), B.at(1), E.at(1))
  rect((calc.min(..xs), calc.min(..ys)), (calc.max(..xs), calc.max(..ys)),
       stroke: accent + 0.7pt, fill: accent.lighten(92%))
  // The Poincaré disk (radius R_d, centre O) meets the circle at right angles, so O is at
  // distance sqrt(r^2 + R_d^2) from P and the geodesic ends where the two circles cross.
  let rd = 2
  let dist = calc.sqrt(r * r + rd * rd)
  let O = (dist * calc.cos(mid), dist * calc.sin(mid))
  let reach = calc.atan(rd / r)
  let i1 = on(mid - reach)
  let i2 = on(mid + reach)
  circle(O, radius: rd, stroke: luma(120) + 0.7pt)
  circle((0, 0), radius: r, stroke: (paint: luma(170), dash: "dotted"))
  arc((0, 0), start: mid - reach, stop: mid + reach, radius: r, anchor: "origin", stroke: black + 0.7pt)
  arc((0, 0), start: ta, stop: tb, radius: r, anchor: "origin", stroke: black + 1.2pt)
  // the straight line through the two ideal endpoints
  line(lerp(i1, i2, -0.1), lerp(i1, i2, 1.1), stroke: (paint: hyp-green, dash: "dashed"))
  content(lerp(i1, i2, 0.25), text(fill: hyp-green, $ell = I_1 times I_2$), anchor: "west", padding: 0.1)
  for (deg, filled, l, anc) in (
    (180deg, true, $E_1$, "east"),
    (0deg, false, none, "west"), (90deg, false, none, "south"), (270deg, false, none, "north"),
  ) {
    circle(on(deg), radius: 0.035, fill: if filled { accent } else { white }, stroke: accent)
    if l != none { content(on(deg), text(fill: accent, l), anchor: anc, padding: 0.1) }
  }
  for (p, l, anc) in (
    (A, $A$, "south-east"), (B, $B$, "north-east"), ((0, 0), $P$, "north-west"),
    (i1, $I_1$, "south-west"), (i2, $I_2$, "north-west"), (O, $O$, "north"),
  ) {
    circle(p, radius: 0.03, fill: black)
    content(p, l, anchor: anc, padding: 0.08)
  }
})

// The basic setup for bounding an arc: a circle of centre C and radius r, the arc from A to
// B, and the four extreme points of the circle. Only the extremes the arc actually passes
// through (filled) can extend the arc's bounds beyond its endpoints.
#let arc-setup = canvas(length: 1.5cm, {
  import draw: *
  set-style(stroke: 0.7pt)
  let r = 1
  let on(a) = (r * calc.cos(a), r * calc.sin(a))
  let mid = 165deg // direction of the arc's midpoint; off the axes on purpose
  let ta = mid - 55deg
  let tb = mid + 55deg
  let A = on(ta)
  let B = on(tb)
  // tight box around the endpoints and the one extreme the arc passes through
  let E = on(180deg)
  let xs = (A.at(0), B.at(0), E.at(0))
  let ys = (A.at(1), B.at(1), E.at(1))
  rect(
    (calc.min(..xs), calc.min(..ys)),
    (calc.max(..xs), calc.max(..ys)),
    stroke: accent + 0.7pt,
    fill: accent.lighten(92%),
  )
  // the full circle, with the arc A--B drawn over it
  circle((0, 0), radius: r, stroke: (paint: luma(170), dash: "dotted"))
  arc((0, 0), start: ta, stop: tb, radius: r, anchor: "origin", stroke: black + 1.2pt)
  // the radius, to fix C and r
  line((0, 0), A, stroke: hyp-green + 1pt, name: "r")
  content("r.mid", text(fill: hyp-green, $r$), anchor: "south-west", padding: 0.05)
  // extreme points: filled where the arc passes through them
  for (deg, l, anc) in (
    (180deg, $E_1$, "east"),
    (90deg, $E_2$, "south"),
    (0deg, $E_3$, "west"),
    (270deg, $E_4$, "north"),
  ) {
    let hit = deg >= ta and deg <= tb
    circle(on(deg), radius: 0.035, fill: if hit { accent } else { white }, stroke: accent)
    content(on(deg), text(fill: accent, l), anchor: anc, padding: 0.1)
  }
  for (p, l, anc) in ((A, $A$, "south-east"), (B, $B$, "north-east"), ((0, 0), $C$, "north-west")) {
    circle(p, radius: 0.03, fill: black)
    content(p, l, anchor: anc, padding: 0.08)
  }
})

// Finding P: the plane meets the disk boundary at I_1, I_2, which lie on a straight chord
// (green). The radii P - I_k are tangent to the unit circle there, so P is where the
// tangents at the chord's endpoints meet.
#let disk-centre-pole = canvas(length: 2.2cm, {
  import draw: *
  set-style(stroke: 0.7pt)
  let pm = 1.55         // |P|
  let phi = 20deg       // direction of P from the origin
  let r = calc.sqrt(pm * pm - 1)
  let alpha = calc.acos(1 / pm)   // angle at O between P and each I_k
  let dir(a) = (calc.cos(a), calc.sin(a))
  let P = (pm * calc.cos(phi), pm * calc.sin(phi))
  let i1 = dir(phi - alpha)
  let i2 = dir(phi + alpha)
  let beta = 90deg - alpha        // half the angle the geodesic subtends at P
  let base = phi + 180deg
  let lerp(p, q, k) = (p.at(0) + k * (q.at(0) - p.at(0)), p.at(1) + k * (q.at(1) - p.at(1)))
  circle((0, 0), radius: 1)
  circle(P, radius: r, stroke: (paint: luma(190), dash: "dotted"))
  arc(P, start: base - beta, stop: base + beta, radius: r,
      anchor: "origin", stroke: accent + 1.2pt)
  // the straight chord where the plane meets the boundary
  line(lerp(i1, i2, -0.2), lerp(i2, i1, -0.2), stroke: (paint: hyp-green, dash: "dashed"))
  content(lerp(i1, i2, 1.2), text(fill: hyp-green, $(a, b) dot U = -c$), anchor: "south", padding: 0.08)
  // tangents to the unit circle at I_k, which are radii of the geodesic circle
  for i in (i1, i2) {
    line(i, P, stroke: hyp-red)
    line((0, 0), i, stroke: (paint: luma(140), dash: "dotted"))
    // right-angle mark at I_k between the directions to O and to P
    let s = 0.09
    let u = (-i.at(0), -i.at(1))
    let d = calc.sqrt(calc.pow(P.at(0) - i.at(0), 2) + calc.pow(P.at(1) - i.at(1), 2))
    let v = ((P.at(0) - i.at(0)) / d, (P.at(1) - i.at(1)) / d)
    line((i.at(0) + s * u.at(0), i.at(1) + s * u.at(1)),
         (i.at(0) + s * (u.at(0) + v.at(0)), i.at(1) + s * (u.at(1) + v.at(1))),
         (i.at(0) + s * v.at(0), i.at(1) + s * v.at(1)), stroke: 0.5pt)
  }
  content(lerp(i1, P, 0.5), text(fill: hyp-red, $r$), anchor: "north-west", padding: 0.06)
  for (p, l, anc) in (
    (i1, $I_1$, "north"), (i2, $I_2$, "south-east"), ((0, 0), $O$, "north-east"), (P, $P$, "west"),
  ) {
    circle(p, radius: 0.025, fill: black)
    content(p, l, anchor: anc, padding: 0.1)
  }
})

// Distance to a geodesic, on the hyperboloid seen from above: each point (x, y, t) of the
// sheet is drawn at (x, y), with t pointing out of the page. The geodesic is the x-axis
// (plane normal n = (0, 1, 0)) and p sits above it at distance d, so at y = sinh d. Every
// point at distance d has ⟨p, n⟩ = y = sinh d, so the equidistant curve is the straight
// (dashed) line y = sinh d in this view.
#let geodesic-distance = canvas(length: 1.3cm, {
  import draw: *
  set-style(stroke: 0.7pt)
  let d = 1.0
  let y = calc.sinh(d)
  let p = (0, y)
  let (x0, x1, y0, y1) = (-2.5, 2.5, -1.0, 1.75)
  // grid, one line every 0.5
  grid((x0, y0), (x1, y1), step: 0.5, stroke: 0.4pt + luma(215))
  line((0, y0), (0, y1 + 0.2), stroke: 0.5pt + luma(110), mark: (end: ">", fill: luma(110), scale: 0.6))
  content((0, y1 + 0.2), $y$, anchor: "south", padding: 0.05)
  // equidistant curve: a straight line from above
  line((x0, y), (x1, y), stroke: (paint: luma(120), dash: "dashed"))
  content((x0, y), text(size: 8pt, fill: luma(90), $y = sinh d$), anchor: "south-west", padding: 0.06)
  // the geodesic
  line((x0, 0), (x1 + 0.2, 0), stroke: accent + 1.2pt, mark: (end: ">", fill: accent, scale: 0.6))
  content((x1 + 0.2, 0), $x$, anchor: "west", padding: 0.05)
  content((1.5, 0), text(size: 8pt, fill: accent, $lorentz(P, arrow(n)) = 0$), anchor: "south", padding: 0.06)
  // normal, drawn off to the side so it doesn't cover the distance; labelled below the axis
  line((-1.25, 0), (-1.25, 0.5), stroke: hyp-green + 0.9pt,
       mark: (end: ">", fill: hyp-green, scale: 0.6))
  content((-1.25, 0), text(size: 8pt, fill: hyp-green, $arrow(n) = (0, 1, 0)$), anchor: "north", padding: 0.08)
  // the distance d, with a right angle at O
  line((0, 0), p, stroke: hyp-red + 1.1pt)
  let s = 0.1
  line((s, 0), (s, s), (0, s), stroke: 0.5pt)
  content((0, y / 2), text(fill: hyp-red, $d$), anchor: "west", padding: 0.08)
  for (q, l, anc) in (
    ((0, 0), $O = (0, 0, 1)$, "north-west"),
    (p, $P = (0, sinh d, cosh d)$, "south-west"),
  ) {
    circle(q, radius: 0.04, fill: black)
    content(q, text(size: 8pt, l), anchor: anc, padding: 0.06)
  }
})

// // ---- Coordinate space diagrams -------------------------------------------------------
//
// // WebGPU Normalized Device Coordinates: x, y in [-1, 1] (+y up) and depth z in [0, 1].
// #let space-ndc = canvas(length: 1cm, {
//   import draw: *
//   set-style(stroke: 0.7pt)
//   let (w, h) = (2.6, 1.8)
//   rect((0, 0), (w, h), fill: accent.lighten(85%))
//   // Axes at origin (0, 0) in the center: +x right, +y up.
//   let o = (w / 2, h / 2)
//   line(o, (o.at(0) + 0.55, o.at(1)), stroke: 0.55pt, mark: (end: ">", fill: black, scale: 0.6))
//   line(o, (o.at(0), o.at(1) + 0.55), stroke: 0.55pt, mark: (end: ">", fill: black, scale: 0.6))
//   content((o.at(0) + 0.55, o.at(1)), text(size: 8pt, $+x$), anchor: "west", padding: 0.06)
//   content((o.at(0), o.at(1) + 0.55), text(size: 8pt, $+y$), anchor: "south", padding: 0.05)
//   circle(o, radius: 0.03, fill: black)
//   // Corner coordinates.
//   for (p, lbl, anc) in (
//     ((0, h), $(-1, 1)$, "south-east"),
//     ((w, h), $(1, 1)$, "south-west"),
//     ((0, 0), $(-1, -1)$, "north-east"),
//     ((w, 0), $(1, -1)$, "north-west"),
//   ) {
//     circle(p, radius: 0.04, fill: black)
//     content(p, text(fill: accent, size: 8.5pt, lbl), anchor: anc, padding: 0.06)
//   }
//   // Depth range z in [0, 1] beside the frame.
//   let zx = w + 1.15
//   line((zx, 0.2), (zx, h - 0.2), stroke: 0.6pt, mark: (end: ">", fill: black, scale: 0.65))
//   line((zx - 0.08, 0.2), (zx + 0.08, 0.2), stroke: 0.6pt)
//   content((zx, 0.14), text(fill: accent, size: 8pt, $z = 0$ #text(fill: luma(90))[(near)]), anchor: "north", padding: 0.04)
//   content((zx, h - 0.12), text(fill: accent, size: 8pt, $z = 1$ #text(fill: luma(90))[(far)]), anchor: "south", padding: 0.04)
// })
//
// // Pixel space: [0, W] x [0, H] with origin at top-left and +y pointing down.
// #let space-px = canvas(length: 1cm, {
//   import draw: *
//   set-style(stroke: 0.7pt)
//   let (w, h) = (2.6, 1.8)
//   rect((0, 0), (w, h), fill: accent.lighten(88%), stroke: none)
//   for i in range(1, 13) {
//     let x = i * 0.2
//     line((x, 0), (x, h), stroke: 0.3pt + accent.lighten(72%))
//   }
//   for j in range(1, 9) {
//     let y = j * 0.2
//     line((0, y), (w, y), stroke: 0.3pt + accent.lighten(72%))
//   }
//   rect((0, 0), (w, h), fill: none)
//   // Axes near top-left origin: +x right, +y down.
//   let a = (0.16, h - 0.16)
//   line(a, (a.at(0) + 0.6, a.at(1)), stroke: 0.55pt, mark: (end: ">", fill: black, scale: 0.6))
//   line(a, (a.at(0), a.at(1) - 0.55), stroke: 0.55pt, mark: (end: ">", fill: black, scale: 0.6))
//   content((a.at(0) + 0.62, a.at(1)), text(size: 8pt, $+x$), anchor: "west", padding: 0.05)
//   content((a.at(0), a.at(1) - 0.57), text(size: 8pt, $+y$), anchor: "north", padding: 0.04)
//   for (p, lbl, anc) in (
//     ((0, h), $(0, 0)$, "south-east"),
//     ((w, h), $(W, 0)$, "south-west"),
//     ((0, 0), $(0, H)$, "north-east"),
//     ((w, 0), $(W, H)$, "north-west"),
//   ) {
//     circle(p, radius: 0.04, fill: black)
//     content(p, text(fill: accent, size: 8.5pt, lbl), anchor: anc, padding: 0.06)
//   }
// })
//
// // View (camera) space: right-handed frame with eye at origin looking down -z.
// #let space-view = canvas(length: 1cm, {
//   import draw: *
//   set-style(stroke: 0.7pt)
//   // Oblique projection: +x right-forward, +y up, -z forward-right into the scene.
//   let P(x, y, z) = (0.45 * x - 0.92 * z, 0.92 * y - 0.32 * x - 0.24 * z)
//   let frustum(z, hw, hh) = (
//     P(-hw, -hh, z), P(hw, -hh, z), P(hw, hh, z), P(-hw, hh, z)
//   )
//   let near-z = -1.4
//   let far-z = -3.0
//   let near-q = frustum(near-z, 0.65, 0.45)
//   let far-q = frustum(far-z, 1.15, 0.8)
//
//   // Far slice and frustum rays behind near slice.
//   line(..far-q, close: true, fill: accent.lighten(90%).transparentize(25%), stroke: (paint: accent, dash: "dashed", thickness: 0.65pt))
//   for i in range(4) {
//     line(P(0, 0, 0), far-q.at(i), stroke: (paint: luma(130), dash: "dotted", thickness: 0.5pt))
//   }
//   // Near slice (blue-ish rectangle style).
//   line(..near-q, close: true, fill: accent.lighten(85%).transparentize(20%), stroke: 0.7pt)
//
//   // Camera axes at the origin O = (0, 0, 0).
//   line(P(0, 0, 0), P(0.9, 0, 0), stroke: 0.6pt, mark: (end: ">", fill: black, scale: 0.6))
//   line(P(0, 0, 0), P(0, 0.9, 0), stroke: 0.6pt, mark: (end: ">", fill: black, scale: 0.6))
//   line(P(0, 0, 0), P(0, 0, -3.55), stroke: 0.6pt + accent, mark: (end: ">", fill: accent, scale: 0.65))
//   content(P(0.9, 0, 0), text(size: 8pt, $+x$), anchor: "north-west", padding: 0.04)
//   content(P(0, 0.9, 0), text(size: 8pt, $+y$), anchor: "south", padding: 0.05)
//   content(P(0, 0, -3.55), text(fill: accent, size: 8pt, $-z$), anchor: "south-west", padding: 0.04)
//
//   circle(P(0, 0, 0), radius: 0.045, fill: black)
//   content(P(0, 0, 0), text(size: 8pt, "eye"), anchor: "east", padding: 0.08)
//   content(near-q.at(0), text(fill: accent, size: 7.5pt, $z = -"near"$), anchor: "north", padding: 0.08)
//   content(far-q.at(0), text(fill: accent, size: 7.5pt, $z = -"far"$), anchor: "north", padding: 0.08)
// })
//
// // World space: 3D Euclidean embedding (flat models in z = 0, hyperboloid above at z = t).
// #let space-world = canvas(length: 1cm, {
//   import draw: *
//   set-style(stroke: 0.7pt)
//   let P(x, y, z) = (0.88 * x - 0.45 * y, 0.9 * z + 0.25 * x + 0.28 * y)
//   let s = 1.45
//   let plane = (P(-s, -s, 0), P(s, -s, 0), P(s, s, 0), P(-s, s, 0))
//   // z = 0 plane in blue-ish rectangle style.
//   line(..plane, close: true, fill: accent.lighten(88%), stroke: 0.7pt)
//   // Unit disk at z = 0.
//   let disk-pts = range(49).map(i => {
//     let a = 2 * calc.pi * i / 48
//     P(calc.cos(a), calc.sin(a), 0)
//   })
//   line(..disk-pts, close: true, fill: accent.lighten(75%), stroke: accent + 0.7pt)
//
//   // Axes.
//   line(P(0, 0, 0), P(1.85, 0, 0), stroke: 0.55pt, mark: (end: ">", fill: black, scale: 0.6))
//   line(P(0, 0, 0), P(0, 1.85, 0), stroke: 0.55pt, mark: (end: ">", fill: black, scale: 0.6))
//   line(P(0, 0, 0), P(0, 0, 2.35), stroke: 0.55pt, mark: (end: ">", fill: black, scale: 0.6))
//   content(P(1.85, 0, 0), text(size: 8pt, $x$), anchor: "west", padding: 0.05)
//   content(P(0, 1.85, 0), text(size: 8pt, $y$), anchor: "east", padding: 0.05)
//   content(P(0, 0, 2.35), text(size: 8pt, $z$), anchor: "south", padding: 0.05)
//
//   // Hyperboloid sheet above z = 1 (drawn as a clean green rim + two cross-section ribs).
//   let R = 1.15
//   let tR = calc.sqrt(1 + R * R)
//   let rim = range(49).map(i => {
//     let a = 2 * calc.pi * i / 48
//     P(R * calc.cos(a), R * calc.sin(a), tR)
//   })
//   let rib-x = range(-16, 17).map(i => {
//     let x = R * i / 16
//     P(x, 0, calc.sqrt(1 + x * x))
//   })
//   let rib-y = range(-16, 17).map(i => {
//     let y = R * i / 16
//     P(0, y, calc.sqrt(1 + y * y))
//   })
//   line(..rim, close: true, fill: hyp-green.lighten(75%).transparentize(40%), stroke: hyp-green + 0.75pt)
//   line(..rib-x, stroke: hyp-green + 0.6pt)
//   line(..rib-y, stroke: hyp-green + 0.6pt)
//   circle(P(0, 0, 1), radius: 0.035, fill: hyp-green, stroke: none)
//
//   content(P(s, -s, 0), text(fill: accent, size: 7.5pt, $z = 0$), anchor: "north-west", padding: 0.05)
//   content(P(R, 0, tR), text(fill: hyp-green, size: 7.5pt, $z = t$), anchor: "west", padding: 0.08)
// })
//
// // Chart space: intrinsic 2D coordinates of flat projections before pan/aspect correction.
// #let space-chart = canvas(length: 1cm, {
//   import draw: *
//   set-style(stroke: 0.7pt)
//   // Left: Poincare disk chart inside [-1, 1]^2.
//   let r = 0.95
//   let c1 = (0, 0.95)
//   rect((c1.at(0) - r, c1.at(1) - r), (c1.at(0) + r, c1.at(1) + r),
//        stroke: (paint: luma(150), dash: "dashed", thickness: 0.55pt))
//   circle(c1, radius: r, fill: accent.lighten(85%), stroke: 0.7pt)
//   line((c1.at(0) - r - 0.15, c1.at(1)), (c1.at(0) + r + 0.2, c1.at(1)),
//        stroke: 0.5pt, mark: (end: ">", fill: black, scale: 0.55))
//   line((c1.at(0), c1.at(1) - r - 0.15), (c1.at(0), c1.at(1) + r + 0.2),
//        stroke: 0.5pt, mark: (end: ">", fill: black, scale: 0.55))
//   content((c1.at(0) + r, c1.at(1)), text(fill: accent, size: 7.5pt, $1$), anchor: "north-west", padding: 0.05)
//   content((c1.at(0), c1.at(1) - r - 0.35), text(size: 8pt, [Poincaré disk]), anchor: "north")
//
//   // Right: Upper half-plane y > 0.
//   let (x0, w, h) = (2.2, 2.2, 1.9)
//   rect((x0, 0), (x0 + w, h), fill: accent.lighten(85%), stroke: none)
//   line((x0, 0), (x0, h), stroke: (paint: accent, dash: "dashed", thickness: 0.6pt))
//   line((x0 + w, 0), (x0 + w, h), stroke: (paint: accent, dash: "dashed", thickness: 0.6pt))
//   line((x0, h), (x0 + w, h), stroke: (paint: accent, dash: "dashed", thickness: 0.6pt))
//   line((x0 - 0.15, 0), (x0 + w + 0.2, 0), stroke: (paint: black, dash: "dashed", thickness: 0.7pt),
//        mark: (end: ">", fill: black, scale: 0.55))
//   let cx = x0 + w / 2
//   line((cx, -0.15), (cx, h + 0.2), stroke: 0.5pt, mark: (end: ">", fill: black, scale: 0.55))
//   circle((cx, 0.9), radius: 0.04, fill: accent, stroke: none)
//   content((cx, 0.9), text(fill: accent, size: 8pt, $(0, 1)$), anchor: "south-west", padding: 0.05)
//   content((cx, 1.45), text(fill: accent, size: 8pt, $y > 0$), anchor: "west", padding: 0.15)
//   content((cx, -0.35), text(size: 8pt, [Upper half-plane]), anchor: "north")
// })


// A camera ray r(t) = P + t d crossing the hyperboloid (in profile) twice.
#let camera-ray = canvas(length: 1cm, {
  import draw: *
  set-style(stroke: 0.7pt)
  // Hyperboloid profile t = sqrt(1 + x^2), centred under the ray.
  let cx = 1.6
  line(
    ..range(41).map(i => {
      let x = -1.7 + 3.4 * i / 40
      (cx + x, calc.sqrt(1 + x * x))
    }),
    stroke: 0.7pt + hyp-green,
  )
  // Camera: a small frustum icon with its apex at the ray's origin.
  let o = (-1, 1.8)
  line(o, (-0.45, 2.05), (-0.55, 1.45), close: true, stroke: 0.8pt)
  // The ray r(t) = o + t dir.
  let dir = (4.8, -0.7)
  let at(t) = (o.at(0) + t * dir.at(0), o.at(1) + t * dir.at(1))
  line(o, at(1), stroke: 0.8pt + accent, mark: (end: ">", fill: accent))
  content(at(1), text(fill: accent, $r(t)$), anchor: "west", padding: 0.1)
  // Hits with the profile: y^2 - (x - cx)^2 = 1, a quadratic in t.
  let x0 = o.at(0) - cx
  let (dx, dy) = dir
  let a = dy * dy - dx * dx
  let b = 2 * (o.at(1) * dy - x0 * dx)
  let c = o.at(1) * o.at(1) - x0 * x0 - 1
  let s = calc.sqrt(b * b - 4 * a * c)
  let hits = ((-b + s) / (2 * a), (-b - s) / (2 * a)).sorted()
  for (i, t) in hits.enumerate() {
    circle(at(t), radius: 0.06, fill: hyp-red, stroke: none)
    content(at(t), text(fill: hyp-red, $I_#(i + 1)$), anchor: "south", padding: 0.12)
  }
})

// The ray of a pixel in NDC (fixed x, y; z from 0 to 1) and, through the inverse projection
// matrix, the same ray in the camera's view frustum.
#let ndc-frustum = canvas(length: 1cm, {
  import draw: *
  set-style(stroke: 0.7pt)
  // Cabinet projection: x right, y up, depth z up and to the right.
  let P(p, shift: 0) = (shift + p.at(0) + 0.55 * p.at(2), p.at(1) + 0.4 * p.at(2))
  // Edges of a box given its 8 corners as f(sx, sy, sz) for signs/ends in {0, 1}.
  // Edges at the back-bottom-left corner (0, 0, 1) are hidden.
  let box(f, shift) = {
    let c(i, j, k) = P(f(i, j, k), shift: shift)
    for (a, b) in (
      ((0, 0, 0), (1, 0, 0)),
      ((0, 1, 0), (1, 1, 0)),
      ((0, 0, 0), (0, 1, 0)),
      ((1, 0, 0), (1, 1, 0)),
      ((0, 1, 1), (1, 1, 1)),
      ((1, 0, 1), (1, 1, 1)),
      ((0, 1, 0), (0, 1, 1)),
      ((1, 0, 0), (1, 0, 1)),
      ((1, 1, 0), (1, 1, 1)),
      ((0, 0, 1), (1, 0, 1)),
      ((0, 0, 1), (0, 1, 1)),
      ((0, 0, 0), (0, 0, 1)),
    ) {
      let hidden = a == (0, 0, 1) or b == (0, 0, 1)
      line(c(..a), c(..b), stroke: if hidden { (dash: "dashed") } else { 0.7pt })
    }
  }
  // NDC: x, y in [-1, 1], z in [0, 1] (drawn 2 units deep).
  let ndc(x, y, z) = (x, y, 2 * z)
  box((i, j, k) => ndc(2 * i - 1, 2 * j - 1, k), 0)
  // The frustum: invert the perspective divide, with near/far depths n and f.
  let (n, f, s) = (1.6, 4.4, 0.27)
  let view(x, y, z) = {
    let d = n * f / (f - z * (f - n))
    (x * d * s, y * d * s, d - n)
  }
  let shift = 6
  box((i, j, k) => view(2 * i - 1, 2 * j - 1, k), shift)

  // The pixel's ray in both spaces.
  let (rx, ry) = (0.35, -0.45)
  let ray = (stroke: 0.9pt + accent, mark: (end: ">", fill: accent))
  line(P(ndc(rx, ry, 0)), P(ndc(rx, ry, 1)), ..ray)
  circle(P(ndc(rx, ry, 0)), radius: 0.05, fill: accent, stroke: none)
  line(P(view(rx, ry, 0), shift: shift), P(view(rx, ry, 1), shift: shift), ..ray)
  circle(P(view(rx, ry, 0), shift: shift), radius: 0.05, fill: accent, stroke: none)

  // "inverse projection matrix" arrow between them (NDC back to view space).
  bezier((2.7, 1.3), (4.5, 1.3), (3.6, 1.8), mark: (end: ">", fill: black))
  content((3.6, 1.8), [inverse projection matrix], anchor: "south", padding: 0.08)
})

// Small right-angle mark at p between the unit directions u and v.
#let right-angle(p, u, v, s: 0.12, stroke: 0.5pt) = draw.line(
  (p.at(0) + s * u.at(0), p.at(1) + s * u.at(1)),
  (p.at(0) + s * (u.at(0) + v.at(0)), p.at(1) + s * (u.at(1) + v.at(1))),
  (p.at(0) + s * v.at(0), p.at(1) + s * v.at(1)),
  stroke: stroke,
)

// Colours of the tile classes in the bounding-quad subdivision.
#let tile-amber = rgb("#f0b100")

// Bounding-quad tiles: a 2x2 grid, each ambiguous tile subdivided up to twice more.
// Generated, not drawn: tiles are classified with the Euclidean SDF of a large disk
// (inside, bottom right), using the r > rho / r < -rho test from the text.
#let tile-subdivisions = canvas(length: 0.9cm, {
  import draw: *
  // Disk whose boundary runs from (1, 0) to (4, 2.7), like her curve.
  let (cx, cy, R) = (5.85, -2.37, 5.40)
  let sdf(x, y) = calc.sqrt(calc.pow(x - cx, 2) + calc.pow(y - cy, 2)) - R
  let tiles = ()
  let todo = ((0, 0, 2, 0), (2, 0, 2, 0), (0, 2, 2, 0), (2, 2, 2, 0))
  while todo.len() > 0 {
    let (x, y, s, depth) = todo.pop()
    let d = sdf(x + s / 2, y + s / 2)
    let rho = s / calc.sqrt(2)
    if d < -rho { tiles.push((x, y, s, accent)) } else if d > rho { tiles.push((x, y, s, hyp-red)) } else if (
      depth == 2
    ) { tiles.push((x, y, s, tile-amber)) } else {
      let h = s / 2
      for (i, j) in ((0, 0), (1, 0), (0, 1), (1, 1)) {
        todo.push((x + i * h, y + j * h, h, depth + 1))
      }
    }
  }
  for (x, y, s, col) in tiles {
    rect((x, y), (x + s, y + s), fill: col.lighten(60%), stroke: 0.7pt)
  }
  // The shape's boundary, running a little past the grid.
  let (a0, a1) = (106deg, 160deg)
  arc((cx + R * calc.cos(a0), cy + R * calc.sin(a0)), start: a0, stop: a1, radius: R, stroke: 1pt)

  // Legend.
  for (k, (col, label)) in ((hyp-red, [Outside]), (tile-amber, [Ambiguous]), (accent, [Inside])).enumerate() {
    let y = 3.2 - 0.6 * k
    rect((4.9, y - 0.18), (5.26, y + 0.18), fill: col.lighten(60%), stroke: 0.5pt)
    content((5.4, y), label, anchor: "west")
  }
})

// One tile classified with a Euclidean SDF, in both decisive cases: on the left x is inside
// the shape with r < -rho, on the right outside with r > rho. Either way B(x, rho), and with it
// the tile, lies in B(x, |r|) and so entirely on one side of the boundary.
#let euclidean-sdf-tiles = canvas(length: 1cm, {
  import draw: *
  set-style(stroke: 0.7pt)
  let dot(p, r: 0.05) = circle(p, radius: r, fill: black, stroke: none)
  // The shape's boundary is a circle of radius R, closest to x at (d, 0), |r| = d.
  let (R, d) = (5.0, 1.9)
  let panel(dx, inside) = group({
    translate((dx, 0))
    // Centre and arc of the shape's boundary; the shape lies to the left when inside.
    let (cx, a0, a1, edge) = if inside { (d - R, -28deg, 28deg, -2.4) } else { (d + R, 152deg, 208deg, 2.9) }
    let p0 = (cx + R * calc.cos(a0), R * calc.sin(a0))
    let p1 = (cx + R * calc.cos(a1), R * calc.sin(a1))
    let col = if inside { hyp-green } else { hyp-red }
    // Shade the shape, between its boundary and a vertical line.
    merge-path(close: true, fill: gray.lighten(75%), stroke: none, {
      arc(p0, start: a0, stop: a1, radius: R)
      line(p1, (edge, p1.at(1)), (edge, p0.at(1)), p0)
    })
    arc(p0, start: a0, stop: a1, radius: R, stroke: 1.1pt)
    for v in (-1, 1) {
      line((v, -1.5), (v, 1.5))
      line((-1.5, v), (1.5, v))
    }
    circle((0, 0), radius: d, stroke: col + 0.8pt)
    let lbl = if inside { $ball(x, -r)$ } else { $ball(x, r)$ }
    content((0, d), text(fill: col, lbl), anchor: "south", padding: 0.05)
    line((0, 0), (d, 0), stroke: col + 0.8pt)
    right-angle((d, 0), (-1, 0), (0, 1), s: 0.1, stroke: col + 0.5pt)
    circle((0, 0), radius: calc.sqrt(2), stroke: accent + 0.9pt)
    content((0, calc.sqrt(2)), text(fill: accent, size: 0.7em, $ball(x, rho)$), anchor: "south", padding: 0.04)
    line((0, 0), (-1, -1), stroke: accent + 0.8pt)
    content((-0.5, -0.5), text(fill: accent, $rho$), anchor: "south-east", padding: 0.05)
    dot((-1, -1))
    dot((0, 0))
    content((0, 0), $x$, anchor: "south-east", padding: 0.06)
    content((0, -2.55), if inside [Inside: $r < -rho$] else [Outside: $r > rho$], anchor: "north")
  })
  panel(0, true)
  panel(6.2, false)
})

// The hyperboloid counterexample, exaggerated: a flat disk bent onto a trough (a half-pipe running away from the
// camera), seen from just above the trough's floor. The disk is B(x, rho); the tile T is the largest screen square
// centred on x with its corners in the disk. The disk's sides climb the walls and show up above its far edge, so the
// middle of T's top edge lies outside the disk (red). Pre-rendered (~800 shaded patches).
#let bent-circle-src() = canvas(length: 5cm, {
  import draw: *
  // Trough of radius `big-r` along z; the disk has radius `r` around (0, `vc`) in unrolled (u, v) coordinates.
  // Camera at (0, `hc`, 0) looking along +z, tilted down by `tilt` radians.
  let (big-r, hc, tilt, vc, r) = (1.0, 0.35, 0.2, 2.8, 2.0)
  let (ca, sa) = (calc.cos(tilt), calc.sin(tilt))
  let surf(u, v) = (big-r * calc.sin(u / big-r), big-r * (1 - calc.cos(u / big-r)), v)
  let proj(p) = {
    let (dx, dy, dz) = (p.at(0), p.at(1) - hc, p.at(2))
    let z = -dy * sa + dz * ca
    (dx / z, (dy * ca + dz * sa) / z)
  }
  // Screen point -> unrolled (u, v): where its ray leaves the trough (the camera is inside the cylinder).
  let unproj(sx, sy) = {
    let (dx, dy, dz) = (sx, sy * ca - sa, sy * sa + ca)
    let a = dx * dx + dy * dy
    let b = 2 * dy * (hc - big-r)
    let c = calc.pow(hc - big-r, 2) - big-r * big-r
    let t = (-b + calc.sqrt(b * b - 4 * a * c)) / (2 * a)
    let (x, y, z) = (t * dx, hc + t * dy, t * dz)
    (big-r * calc.atan2(big-r - y, x).rad(), z)
  }
  let in-disk(sx, sy) = {
    let (u, v) = unproj(sx, sy)
    calc.sqrt(u * u + calc.pow(v - vc, 2)) <= r
  }
  // The tile: centred on x, as large as possible with all four corners in the disk.
  let (cx, cy) = proj(surf(0, vc))
  let (lo, hi) = (0.0, 1.0)
  for _ in range(40) {
    let s = (lo + hi) / 2
    let ok = ((-1, -1), (1, -1), (1, 1), (-1, 1)).all(((i, j)) => in-disk(cx + i * s, cy + j * s))
    if ok { lo = s } else { hi = s }
  }
  let s = lo

  // Lambert shading: the trough's normal at u points at its axis.
  let light = (-0.35, 0.85, -0.4)
  let light-len = calc.sqrt(light.map(a => a * a).sum())
  let shade(u) = {
    let n = (-calc.sin(u / big-r), calc.cos(u / big-r), 0)
    0.45 + 0.55 * calc.max(0, n.zip(light).map(((a, b)) => a * b).sum() / light-len)
  }
  // Clip polygons to the visible window (Sutherland-Hodgman), since walls near the camera project far off.
  let (x0, x1, y0, y1) = (-1.0, 1.0, -0.32, 0.9)
  let clip-poly(pts) = {
    let pts = pts
    for (ax, bound, sign) in ((0, x0, 1), (0, x1, -1), (1, y0, 1), (1, y1, -1)) {
      if pts.len() == 0 { break }
      let out = ()
      for i in range(pts.len()) {
        let (p, q) = (pts.at(i), pts.at(calc.rem(i + 1, pts.len())))
        let (dp, dq) = (sign * (p.at(ax) - bound), sign * (q.at(ax) - bound))
        if dp >= 0 { out.push(p) }
        if (dp >= 0) != (dq >= 0) {
          let t = dp / (dp - dq)
          out.push((p.at(0) + t * (q.at(0) - p.at(0)), p.at(1) + t * (q.at(1) - p.at(1))))
        }
      }
      pts = out
    }
    pts
  }
  let patch(pts, fill) = {
    let pts = clip-poly(pts)
    if pts.len() >= 3 { line(..pts, close: true, fill: fill, stroke: fill + 0.3pt) }
  }

  // The trough, with a faint grid so it reads as a curved surface.
  let (nu, nv, u-max, v0, v1) = (26, 20, 130 / 180 * calc.pi, 0.6, 6.0)
  for i in range(nu) {
    for j in range(nv) {
      let (ua, ub) = (-u-max + 2 * u-max * i / nu, -u-max + 2 * u-max * (i + 1) / nu)
      let (va, vb) = (v0 + (v1 - v0) * j / nv, v0 + (v1 - v0) * (j + 1) / nv)
      let corners = ((ua, va), (ub, va), (ub, vb), (ua, vb)).map(((u, v)) => proj(surf(u, v)))
      let g = luma(int(255 * (0.5 + 0.45 * shade((ua + ub) / 2))))
      let pts = clip-poly(corners)
      if pts.len() >= 3 { line(..pts, close: true, fill: g, stroke: luma(150) + 0.25pt) }
    }
  }
  // Red under the disk: only the part of the tile outside the disk stays visible.
  patch(((cx - s, cy - s), (cx + s, cy - s), (cx + s, cy + s), (cx - s, cy + s)), hyp-red.lighten(30%))
  // The disk, shaded like the surface it lies on.
  let (rings, sectors) = (8, 96)
  let disk-pt(k, i) = {
    let (rad, th) = (r * k / rings, 2 * calc.pi * i / sectors)
    proj(surf(rad * calc.cos(th), vc + rad * calc.sin(th)))
  }
  for k in range(rings) {
    for i in range(sectors) {
      let u-mid = r * (k + 0.5) / rings * calc.cos(2 * calc.pi * (i + 0.5) / sectors)
      let tone = shade(u-mid)
      patch((disk-pt(k, i), disk-pt(k + 1, i), disk-pt(k + 1, i + 1), disk-pt(k, i + 1)), accent.lighten(
        25% + 60% * tone,
      ))
    }
  }
  line(..range(sectors).map(i => disk-pt(rings, i)), close: true, stroke: accent + 1pt)
  // The tile and its points.
  rect((cx - s, cy - s), (cx + s, cy + s), stroke: 0.9pt)
  for (i, j) in ((-1, -1), (1, -1), (1, 1), (-1, 1)) {
    circle((cx + i * s, cy + j * s), radius: 0.012, fill: black, stroke: none)
  }
  circle((cx, cy), radius: 0.012, fill: black, stroke: none)
  content((cx, cy), $x$, anchor: "north-west", padding: 0.015)
  content((cx - s, cy - s), $T$, anchor: "north-east", padding: 0.02)
  content((-0.62, -0.17), text(fill: accent, $ball(x, rho)$), anchor: "east")
  content((cx, y1 - 0.06), [$T subset.eq.not ball(x, rho)$], anchor: "north")
  line((cx, y1 - 0.15), (cx, cy + 0.6 * s), mark: (end: ">", fill: black), stroke: 0.6pt)
  rect((x0, y0), (x1, y1), stroke: luma(120) + 0.5pt)
})
#let bent-circle = prerendered("bent-circle")
