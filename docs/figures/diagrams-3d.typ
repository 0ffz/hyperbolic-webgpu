// 3D figures of the hyperboloid model, drawn with CeTZ's `ortho` projection.
//
// How these work: every surface is a mesh of small filled quads, and `ortho` sorts all
// drawables back to front (painter's algorithm), so hidden parts come out right without
// any silhouette maths. Two things follow from the sorting being per drawable:
//   - Keep pieces small. A big quad or one long curve gets a single depth and can end up
//     wholly in front of / behind something it actually passes through. Use `curve3d`
//     for curves, which splits them into short segments.
//   - Things that must always be on top go in a second `view` block after the first,
//     with `sorted: false`: points, labels, and curves lying *on* a surface (a curve in
//     the cutting plane ties with the plane's quads in depth, and the quads win).
//   - Surfaces that pass through each other can't be fixed by sorting: a quad crossing a
//     plane gets one depth and lands wholly in front of it or behind it. Split the other
//     surface along the plane with `sides(n)` and draw it in layers instead: far side,
//     plane, near side (see `plane-cut`). With an orthographic camera this is exact, since
//     the view ray to a point behind a plane crosses that plane first.
//
// Style: mesh grid lines take the colour of their mesh's fill (`stroke: auto` in `sheet`),
// so the grid stays faint and covers the seams between quads. Don't use white grid lines.
//
// All coordinates are hyperboloid coordinates (x, y, w), with w pointing up on the page.
//
// To add a figure: copy `plane-cut` below, keep the helpers, and change the scene.
#import "@preview/cetz:0.5.2": canvas, draw
#import "/lib/template.typ": accent, hyp-green, hyp-red, lorentz
#import "/figures/prerendered.typ": prerendered

// ---- Maths ---------------------------------------------------------------------------

// n + 1 evenly spaced samples from a to b.
#let lin(n, a, b) = range(n + 1).map(i => a + (b - a) * i / n)

#let add(p, q) = p.zip(q).map(((a, b)) => a + b)
#let scale(k, p) = p.map(a => k * a)
#let dot(p, q) = p.zip(q).map(((a, b)) => a * b).sum()
#let cross(p, q) = (
  p.at(1) * q.at(2) - p.at(2) * q.at(1),
  p.at(2) * q.at(0) - p.at(0) * q.at(2),
  p.at(0) * q.at(1) - p.at(1) * q.at(0),
)
#let normalize(p) = scale(1 / calc.sqrt(dot(p, p)), p)

// Lorentz form <P, Q> = x_P x_Q + y_P y_Q - t_P t_Q, with <P, P> = -1 on the sheet.
#let mink(p, q) = p.at(0) * q.at(0) + p.at(1) * q.at(1) - p.at(2) * q.at(2)

// The point of the upper sheet above (x, y).
#let lift(x, y) = (x, y, calc.sqrt(1 + x * x + y * y))

// Projection through (0, 0, -1) onto the Poincaré disk at w = 0.
#let to-disk(p) = (p.at(0) / (1 + p.at(2)), p.at(1) / (1 + p.at(2)), 0)

// The geodesic through A and B, parametrised by arc length: γ(0) = A, γ(d) = B.
// Returns (γ, d). It is the sheet cut by the plane through O, A and B.
#let geodesic(A, B) = {
  let d = calc.acosh(-mink(A, B))
  let W = scale(1 / calc.sinh(d), add(B, scale(-calc.cosh(d), A)))
  (u => add(scale(calc.cosh(u), A), scale(calc.sinh(u), W)), d)
}

// The geodesic cut out by the plane n . X = 0 through O (a Euclidean normal, as in the
// Desmos sketch), parametrised by arc length from its lowest point M. Needs a^2 + b^2 > c^2,
// or the plane misses the sheet. Returns (γ, M, W) with γ(u) = cosh(u) M + sinh(u) W; the
// ends of the geodesic head off in the light-like directions M ± W.
#let geodesic-of(n) = {
  let (a, b, c) = n
  let h = calc.sqrt(a * a + b * b)
  let s = 1 / calc.sqrt(h * h / (c * c) - 1)
  let M = (-s * a / h, -s * b / h, calc.sqrt(1 + s * s))
  let W = (-b / h, a / h, 0)
  (u => add(scale(calc.cosh(u), M), scale(calc.sinh(u), W)), M, W)
}

// Whether p lies inside the cylinder of radius R about the w axis (i.e. within the rim).
#let within(R) = p => p.at(0) * p.at(0) + p.at(1) * p.at(1) <= R * R

// ---- Clipping ------------------------------------------------------------------------
// A region is a list of affine functions f, and p is inside when f(p) <= 0 for all of them.

// The solid cylinder r <= R, w0 <= w <= w1 (its side approximated by a k-gon).
#let cylinder(R, t0, t1, k: 64) = (
  p => t0 - p.at(2),
  p => p.at(2) - t1,
  ..range(k).map(i => {
    let a = 2 * calc.pi * i / k
    p => p.at(0) * calc.cos(a) + p.at(1) * calc.sin(a) - R
  }),
)

// Clips a convex polygon to a region (Sutherland–Hodgman), giving clean straight edges
// where a mesh would otherwise end in a staircase.
#let clip-poly(poly, region) = {
  for f in region {
    if poly.len() == 0 { break }
    let out = ()
    for (i, p) in poly.enumerate() {
      let q = poly.at(calc.rem(i + 1, poly.len()))
      let (fp, fq) = (f(p), f(q))
      if fp <= 0 { out.push(p) }
      if fp * fq < 0 { out.push(add(p, scale(fp / (fp - fq), add(q, scale(-1, p))))) }
    }
    poly = out
  }
  poly
}

// ---- Drawing -------------------------------------------------------------------------

// Hyperboloid (x, y, w) -> CeTZ (x, w, y), so w is "up" in the default ortho camera.
#let V(p) = (p.at(0), p.at(2), p.at(1))

// The camera every figure in this file shares. Pass `sorted: false` for an overlay.
#let view(sorted: true, x: 20deg, y: 30deg, body) = draw.ortho(x: x, y: y, sorted: sorted, body)

// The direction from the scene towards the camera of `view(x: x, y: y)`, in (x, y, w).
// (`ortho` rotates by x, then y, and draws larger view-space z on top.)
#let toward-camera(x: 20deg, y: 30deg) = (
  calc.cos(x) * calc.sin(y),
  calc.cos(x) * calc.cos(y),
  calc.sin(x),
)

// The two sides of the plane n . X = k as clip regions, `far` (away from the camera of
// `view(..cam)`) and `near`.
#let sides(n, k: 0, ..cam) = {
  let s = if dot(n, toward-camera(..cam)) >= 0 { 1 } else { -1 }
  let f = p => s * (dot(n, p) - k)
  (far: (f,), near: (p => -f(p),))
}

// Upper sheet w = sqrt(1 + r^2) for r <= R, as a polar mesh. `clip` (a region, see
// Clipping) keeps only part of it, cutting quads exactly along the region's planes.
#let sheet(
  R: 2,
  rings: 10,
  sectors: 32,
  fill: hyp-green.lighten(60%).transparentize(30%),
  stroke: auto,
  clip: none,
) = {
  if stroke == auto { stroke = 0.3pt + fill }
  let rs = lin(rings, 0, R)
  let angles = lin(sectors, 0, 2 * calc.pi)
  let H(r, a) = (r * calc.cos(a), r * calc.sin(a), calc.sqrt(1 + r * r))
  for i in range(rings) {
    for j in range(sectors) {
      let (r0, r1, a0, a1) = (rs.at(i), rs.at(i + 1), angles.at(j), angles.at(j + 1))
      let quad = (H(r0, a0), H(r1, a0), H(r1, a1), H(r0, a1))
      if clip != none { quad = clip-poly(quad, clip) }
      if quad.len() > 2 { draw.line(..quad.map(V), close: true, fill: fill, stroke: stroke) }
    }
  }
}

// The patch {origin + u e1 + v e2 : u in us, v in vs} of a plane, as a grid. `us`, `vs`
// are (from, to) ranges. Only quads whose centre satisfies `keep` are drawn, e.g.
// `keep: within(R)` to trim the plane to the sheet's rim; `clip: cylinder(...)` trims it
// exactly instead.
#let plane-patch(
  e1,
  e2,
  origin: (0, 0, 0),
  us: (-1, 1),
  vs: (-1, 1),
  n: 10,
  keep: p => true,
  clip: none,
  fill: accent.lighten(30%).transparentize(70%),
  stroke: none,
) = {
  let region = clip
  let us = lin(n, ..us)
  let vs = lin(n, ..vs)
  let pt(u, v) = add(origin, add(scale(u, e1), scale(v, e2)))
  for i in range(n) {
    for j in range(n) {
      let (u0, u1, v0, v1) = (us.at(i), us.at(i + 1), vs.at(j), vs.at(j + 1))
      let quad = (pt(u0, v0), pt(u1, v0), pt(u1, v1), pt(u0, v1))
      if region != none { quad = clip-poly(quad, region) }
      if quad.len() > 2 and keep(pt((u0 + u1) / 2, (v0 + v1) / 2)) {
        draw.line(..quad.map(V), close: true, fill: fill, stroke: stroke)
      }
    }
  }
}

// An orthonormal basis (e1, e2) of the plane with normal n: e2 is horizontal and e1
// points upwards.
#let basis(n) = {
  let e2 = normalize(cross(n, (0, 0, 1)))
  let e1 = normalize(cross(e2, n))
  if e1.at(2) < 0 { e1 = scale(-1, e1) }
  (e1, e2)
}

// An orthonormal basis (e1, e2) of the plane through O, A and B: e2 is horizontal and e1
// points upwards, so `plane-patch(e1, e2, us: (0, h), ...)` gives a patch rising from O.
#let plane-basis(A, B) = basis(cross(A, B))

// The Poincaré disk at w = 0.
#let disk(fill: luma(225).transparentize(25%), stroke: 0.6pt + black) = {
  draw.line(
    ..lin(64, 0, 2 * calc.pi).map(a => V((calc.cos(a), calc.sin(a), 0))),
    close: true,
    fill: fill,
    stroke: stroke,
  )
}

// A polyline through 3D points, drawn as separate segments so each one is depth-sorted
// on its own (and can pass behind a surface partway along).
#let curve3d(pts, stroke: black) = {
  for i in range(pts.len() - 1) {
    draw.line(V(pts.at(i)), V(pts.at(i + 1)), stroke: stroke)
  }
}

// A dot with a label, for the overlay block.
#let point3d(p, label, anchor: "south-west") = {
  draw.circle(V(p), radius: 0.035, fill: black, stroke: none)
  draw.content(V(p), text(size: 8pt, label), anchor: anchor, padding: 0.07)
}

// ---- Figures -------------------------------------------------------------------------

// The plane through O, A and B cuts the sheet in the geodesic through A and B; projecting
// through (0, 0, -1) maps it to a circular arc in the Poincaré disk.
#let plane-cut() = canvas(length: 1.4cm, {
  import draw: *
  let R = 2 // rim of the sheet
  let A = lift(-0.3, -0.75)
  let B = lift(-1.5, 0.5)
  let (geo, d) = geodesic(A, B)
  let (e1, e2) = plane-basis(A, B)
  let thin = hyp-red.lighten(40%) + 0.7pt
  let bold = hyp-red + 1.4pt

  // Seen from above, the disk at w = 0 is behind everything else. The sheet is split along
  // the plane through O, A, B (normal A × B) and drawn around it, and so is the w axis.
  let (far, near) = sides(cross(A, B))
  let tR = calc.sqrt(1 + R * R)
  let axis(half) = curve3d(lin(30, 0, 2.9).map(t => (0, 0, t)).filter(p => half.all(f => f(p) <= 0)), stroke: 0.5pt)
  view(disk())
  view({
    sheet(R: R, clip: far)
    axis(far)
  })
  // The plane through O, A, B, trimmed to the rim's cylinder and height.
  view(plane-patch(e1, e2, us: (0, 2.6), vs: (-2.2, 2.2), n: 16, clip: cylinder(R, 0, tR)))
  view({
    sheet(R: R, clip: near)
    axis(near)
  })
  view(sorted: false, line(V((0, 0, 2.9)), V((0, 0, 3)), stroke: 0.5pt, mark: (end: ">", fill: black)))

  view(sorted: false, {
    // The geodesic on the sheet (up to the rim) and its image in the disk.
    curve3d(lin(160, -4, 4 + d).map(geo).filter(within(R)), stroke: thin)
    curve3d(lin(30, 0, d).map(geo), stroke: bold)
    curve3d(lin(200, -8, 8 + d).map(u => to-disk(geo(u))), stroke: thin)
    curve3d(lin(30, 0, d).map(u => to-disk(geo(u))), stroke: bold)

    content(V((0, 0, 3)), $w$, anchor: "south", padding: 0.06)
    point3d((0, 0, 0), $O$, anchor: "north-west")
    point3d(A, $A$, anchor: "north-west")
    point3d(B, $B$, anchor: "east")
    point3d(to-disk(A), $A'$, anchor: "south-west")
    point3d(to-disk(B), $B'$, anchor: "north-east")
  })
})

// A line on the hyperboloid is the sheet cut by a plane n . X = 0 through O (grey). Its
// ends at infinity are light-like directions in that plane, and projecting them through
// S = (0, 0, -1) moves them into the parallel plane through S, n . (X + (0, 0, 1)) = 0
// (red). So the ideal points I_1, I_2 in the disk lie on that plane's trace
// a x + b y + c = 0 (blue), and the image of the line is the arc about P = -(a, b) / c.
// From the Desmos sketch in figures/desmos.json.
#let ideal-plane(x: 25deg, y: 10deg) = canvas(length: 1.4cm, {
  let n = (1.6, 1, 1.1)
  let (a, b, c) = n
  let R = 1.6 // rim of the sheet
  let tR = calc.sqrt(1 + R * R)
  let region = cylinder(R, -1.25, tR)
  let S = (0, 0, -1)
  let P = (-a / c, -b / c, 0)
  let (geo, M, W) = geodesic-of(n)
  let (I1, I2) = (add(M, W), add(M, scale(-1, W))).map(d => scale(1 / d.at(2), d))
  let (I1, I2) = (add(S, I1), add(S, I2)) // S + (M ± W) / w_M lands at w = 0
  let (e1, e2) = basis(n)
  let cam = (x: x, y: y)
  let line-col = hyp-red
  let rays = (I1, I2).map(I => (S, add(S, scale(1.8, add(I, scale(-1, S))))))
  import draw: *

  // Seen from above, whatever lies below w = 0 is behind the disk, so draw in three layers
  // (below, disk, above) and leave only the sorting within a layer to `ortho`. Each plane
  // is split at w = 0 for this.
  let planes(half) = {
    let patch = (us: (-4, 4), vs: (-4, 4), n: 28, clip: (..region, half))
    plane-patch(e1, e2, ..patch, fill: luma(130).transparentize(72%))
    plane-patch(e1, e2, origin: S, ..patch, fill: accent.lighten(20%).transparentize(75%))
  }
  view(..cam, planes(p => p.at(2)))
  view(..cam, disk())
  // Above w = 0 the sheet passes through both planes, so it is cut into three slabs along
  // them and drawn back to front with the planes in between. The two planes are parallel
  // (n . X = 0 through O, n . X = n . S through S), so one of them is the farther one.
  let up = p => -p.at(2)
  let patch = (us: (-4, 4), vs: (-4, 4), n: 28, clip: (..region, up))
  let grey = plane-patch(e1, e2, ..patch, fill: luma(130).transparentize(72%))
  let blue = plane-patch(e1, e2, origin: S, ..patch, fill: accent.lighten(20%).transparentize(75%))
  let (k0, kS) = (0, dot(n, S))
  let (far0, near0) = sides(n, k: k0, ..cam).values()
  let (farS, nearS) = sides(n, k: kS, ..cam).values()
  // Whether the plane through S is the farther of the two.
  let S-behind = farS.all(f => f((0, 0, 0)) > 0)
  let (back, front) = if S-behind { (blue, grey) } else { (grey, blue) }
  let (behind, between, before) = if S-behind {
    (farS, (..nearS, ..far0), near0)
  } else {
    (far0, (..near0, ..farS), nearS)
  }
  let axis(half) = curve3d(lin(30, 0, 2.3).map(t => (0, 0, t)).filter(p => half.all(f => f(p) <= 0)), stroke: 0.5pt)
  for (i, slab) in (behind, between, before).enumerate() {
    view(..cam, {
      sheet(R: R, clip: slab)
      axis(slab)
    })
    if i == 0 { view(..cam, back) }
    if i == 1 { view(..cam, front) }
  }
  view(..cam, sorted: false, line(V((0, 0, 2.3)), V((0, 0, 2.4)), stroke: 0.5pt, mark: (end: ">", fill: black)))

  view(..cam, sorted: false, {
    // Rays from S towards the line's ends: they run in the red plane, through I_1, I_2.
    for (from, to) in rays {
      line(V(from), V(to), stroke: (paint: accent, thickness: 0.5pt, dash: "dashed"))
    }
    // The trace of the red plane in w = 0, and the radii from P to the ideal points.
    line(V(I1), V(I2), stroke: accent + 1pt)
    for I in (I1, I2) { line(V(P), V(I), stroke: (paint: accent, thickness: 0.5pt, dash: "dotted")) }

    // The line on the sheet, and its image arc in the disk.
    curve3d(lin(120, -3, 3).map(geo).filter(within(R)), stroke: line-col + 1.2pt)
    curve3d(lin(160, -8, 8).map(u => to-disk(geo(u))), stroke: line-col + 1.2pt)

    // The normal.
    line(V((0, 0, 0)), V(n), stroke: 0.9pt, mark: (end: ">", fill: black))
    content(V(n), $arrow(n)$, anchor: "south-west", padding: 0.05)

    content(V((0, 0, 2.4)), $w$, anchor: "south", padding: 0.06)
    point3d((0, 0, 0), $O$, anchor: "north-east")
    point3d(S, $S$, anchor: "north-west")
    point3d(P, $P$, anchor: "north")
    point3d(I1, $I_1$, anchor: "east")
    point3d(I2, $I_2$, anchor: "north-west")
  })
})

// The spherical warm-up for `triangle-normals`: n = A × B is normal to the plane through
// O, A and B, and that plane cuts the unit sphere in the great circle through A and B.
//
// Unlike the figures above this doesn't use `ortho`'s sorting. Everything here splits
// cleanly at depth 0 (relative to the camera), so it is drawn in layers by hand: the far
// half of the plane, then the opaque sphere, then what lies inside the sphere drawn faintly
// over it (x-ray style), then the near half of the plane. Coordinates are (x, y, z), z up.
#let sphere-normal(azimuth: 35deg, elevation: 20deg) = canvas(length: 2cm, {
  let (ca, sa, ce, se) = (calc.cos(azimuth), calc.sin(azimuth), calc.cos(elevation), calc.sin(elevation))
  let toward = (ce * ca, ce * sa, se) // towards the viewer
  let right = (-sa, ca, 0)
  let up = (-se * ca, -se * sa, ce)
  let P(p) = (dot(p, right), dot(p, up))
  let sph(lat, lon) = (calc.cos(lat) * calc.cos(lon), calc.cos(lat) * calc.sin(lon), calc.sin(lat))

  let A = sph(-15deg, -16deg)
  let B = sph(-6deg, 81deg)
  let n = normalize(cross(A, B))
  // Basis of the plane: f points at the viewer as much as possible, g completes it, so
  // the near half is cos(s) > 0.
  let f = normalize(add(toward, scale(-dot(toward, n), n)))
  let g = cross(n, f)
  let circ(r, s) = add(scale(r * calc.cos(s), f), scale(r * calc.sin(s), g))
  let ring(r, s0, s1) = lin(48, s0, s1).map(s => P(circ(r, s)))
  let R = 1.45 // radius of the plane's disk
  let L = 1.75 // length of the normal arrow

  let plane-fill = accent.lighten(35%).transparentize(72%)
  let plane-edge = accent.lighten(20%) + 0.5pt
  let faint = 0.5pt + luma(110)
  let tip = scale(L, n)
  let k = 0.16 // size of the right-angle mark
  let mark-pts = (scale(k, g), add(scale(k, g), scale(k, n)), scale(k, n))
  import draw: *

  // ---- Far half of the plane, outside the sphere.
  line(..ring(R, 90deg, 270deg), ..ring(1, 270deg, 90deg), close: true, fill: plane-fill, stroke: none)
  line(..ring(R, 90deg, 270deg), stroke: plane-edge)

  // ---- The sphere, lit from the upper left.
  circle((0, 0), radius: 1, stroke: 0.7pt + luma(70), fill: gradient.radial(
    white, luma(232), luma(185),
    center: (32%, 28%),
    radius: 75%,
  ))

  // ---- Inside the sphere, seen through it.
  line(..ring(1, 0deg, 360deg), close: true, fill: accent.lighten(35%).transparentize(85%), stroke: none)
  line(..ring(1, 90deg, 270deg), stroke: (paint: hyp-red.lighten(35%), thickness: 0.8pt, dash: "dashed"))
  for X in (A, B) { line((0, 0), P(X), stroke: faint) }
  line((0, 0), P(n), stroke: (paint: hyp-green.lighten(25%), thickness: 0.8pt, dash: "dashed"))
  line(..mark-pts.map(P), stroke: faint)

  // ---- Near half of the plane, and what's on or outside the sphere.
  line(..ring(R, -90deg, 90deg), ..ring(1, 90deg, -90deg), close: true, fill: plane-fill, stroke: none)
  line(..ring(R, -90deg, 90deg), stroke: plane-edge)
  line(..ring(1, -90deg, 90deg), stroke: hyp-red + 1.3pt)
  line(P(n), P(tip), stroke: hyp-green + 1pt, mark: (end: ">", fill: hyp-green, scale: 0.8))

  content(P(tip), text(fill: hyp-green, $arrow(n) = A times B$), anchor: "south", padding: 0.08)
  content(P(circ(R, 25deg)), text(fill: accent, size: 9pt, $arrow(n) #sym.dot.op X = 0$), anchor: "north-west", padding: 0.04)
  circle((0, 0), radius: 0.022, fill: black, stroke: none)
  content((0, 0), text(size: 9pt, $O$), anchor: "north-east", padding: 0.05)
  for (X, l, anc) in ((A, $A$, "north-east"), (B, $B$, "south-west")) {
    circle(P(X), radius: 0.03, fill: black, stroke: none)
    content(P(X), l, anchor: anc, padding: 0.06)
  }
})

// The upper half of the light cone <X, X> = 0 (after Ratcliffe's Figure 3.1.1) with the
// hyperboloid <X, X> = -1 inside it. Inside the cone <X, X> < 0 (time-like), outside
// <X, X> > 0 (space-like), and on it <X, X> = 0 (light-like).
//
// Drawn in 2D with our own orthographic projection, like `sphere-normal`, so the cone can
// stay a line drawing. Its silhouettes are the generators where the surface normal
// (cos φ, sin φ, -1) is perpendicular to the view direction
// v = (cos e cos a, cos e sin a, sin e), i.e. cos(φ - a) = tan(e).
#let light-cone-src(azimuth: -60deg, elevation: 15deg) = canvas(length: 1.25cm, {
  let (ca, sa, ce, se) = (calc.cos(azimuth), calc.sin(azimuth), calc.cos(elevation), calc.sin(elevation))
  let toward = (ce * ca, ce * sa, se)
  let right = (-sa, ca, 0)
  let up = (-se * ca, -se * sa, ce)
  let P(p) = (dot(p, right), dot(p, up))
  let depth(p) = dot(p, toward)

  let h = 2 // height of the cone
  let R = calc.sqrt(h * h - 1) // the sheet reaches the rim at w = h
  let rim(t, a) = (t * calc.cos(a), t * calc.sin(a), t)
  let sheet-pt(r, a) = (r * calc.cos(a), r * calc.sin(a), calc.sqrt(1 + r * r))
  let s = calc.acos(calc.tan(elevation)) // silhouettes at azimuth ± s

  let cone = 0.5pt + black
  let axis = 0.4pt + luma(90)
  let pointer = (stroke: 0.4pt, mark: (end: ">", fill: black, scale: 0.6))
  let label(body) = text(size: 9pt, body)
  import draw: *

  // ---- Axes, drawn first so the sheet shades over them.
  let L = 2.3
  let T = h + 1.0
  line(P((0, 0, -0.4)), P((0, 0, T)), stroke: axis)
  line(P((-L, 0, 0)), P((L, 0, 0)), stroke: axis)
  line(P((0, -L, 0)), P((0, L, 0)), stroke: axis)

  // ---- The sheet w = sqrt(1 + r^2), as a polar mesh sorted back to front.
  let quads = ()
  let (rings, sectors) = (8, 32)
  let rs = lin(rings, 0, R)
  let angles = lin(sectors, 0deg, 360deg)
  for i in range(rings) {
    for j in range(sectors) {
      let (r0, r1, a0, a1) = (rs.at(i), rs.at(i + 1), angles.at(j), angles.at(j + 1))
      let q = (sheet-pt(r0, a0), sheet-pt(r1, a0), sheet-pt(r1, a1), sheet-pt(r0, a1))
      quads.push((depth(sheet-pt((r0 + r1) / 2, (a0 + a1) / 2)), q))
    }
  }
  for (_, q) in quads.sorted(key: it => it.at(0)) {
    let col = hyp-green.lighten(55%).transparentize(35%)
    line(..q.map(P), close: true, fill: col, stroke: 0.25pt + col)
  }

  // ---- The cone: rim and silhouette generators.
  line(..lin(64, 0deg, 360deg).map(a => P(rim(h, a))), close: true, stroke: cone)
  for a in (azimuth - s, azimuth + s) { line((0, 0), P(rim(h, a)), stroke: cone) }

  // ---- Labels.
  content(P((0, 0, T)), $w$, anchor: "south", padding: 0.05)
  content(P((0, L, 0)), $x$, anchor: "west", padding: 0.08)
  content(P((L, 0, 0)), $y$, anchor: "north-east", padding: 0.05)
  let (r, a) = (0.9, azimuth + 40deg)
  content(P(sheet-pt(r, a)), label[$H^2$], anchor: "north-west", padding: 0.05)

  // Time-like: above the cone, pointing into it.
  let top = P(rim(h, azimuth + 180deg)).at(1)
  let tl-at = (-1.6, top + 0.7)
  line(tl-at, P(sheet-pt(0.8, azimuth - 110deg)), ..pointer)
  content(tl-at, label[*time-like* \ $lorentz(X, X) < 0$], anchor: "south", padding: 0.05)

  // Light-like: pointing at the right-hand silhouette.
  let on-cone = P(rim(1.4, azimuth + s))
  let ll-at = (on-cone.at(0) + 0.9, on-cone.at(1) + 0.3)
  line(ll-at, on-cone, ..pointer)
  content(ll-at, label[*light-like* \ $lorentz(X, X) = 0$], anchor: "south-west", padding: 0.03)

  // Space-like: off to the right of the cone.
  content((2.0, 0.35), label[*space-like* \ $lorentz(X, X) > 0$], anchor: "west")
})

// Pre-rendered (figures/render.typ); `light-cone-src` draws it.
#let light-cone() = prerendered("light-cone")

// A line from a point and a direction, in the plane and on the hyperboloid (redrawn from the
// last page of the notebook). In both, P (blue) is a point on the line and v (green) its
// direction / tangent at P. Copying v to the origin shows that P and v span the plane
// through O (shaded) that cuts out the line: the plane w = 1 for homogeneous coordinates
// (left), the sheet for H^2 (right). Both panels use the same plane n . X = 0.
#let line-span-n = (-1, -0.35, 0.55)
#let line-span-cam = (x: 15deg, y: 45deg)

#let line-span-labels(P, v, line-col) = {
  import draw: circle, content, line
  let O = (0, 0, 0)
  let vec(from, to, col) = line(V(from), V(to), stroke: col + 1pt, mark: (end: ">", fill: col, scale: 0.7))
  vec(O, P, accent)
  vec(P, add(P, v), hyp-green)
  vec(O, v, hyp-green)
  content(V(scale(0.55, P)), text(fill: accent, $P$), anchor: "west", padding: 0.08)
  content(V(add(P, v)), text(fill: hyp-green, $arrow(v)$), anchor: "south", padding: 0.08)
  content(V(v), text(fill: hyp-green, $arrow(v)$), anchor: "north-west", padding: 0.04)
  point3d(O, $O$, anchor: "north-east")
  circle(V(P), radius: 0.035, fill: black, stroke: none)
}

#let line-span-euclidean() = canvas(length: 1.3cm, {
  import draw: circle, content, line
  let n = line-span-n
  let (a, b, c) = n
  let (e1, e2) = basis(n)
  // The line a x + b y + c = 0 in w = 1, from its point P closest to the w axis.
  let d = normalize((-b, a, 0))
  let P0 = (-a * c / (a * a + b * b), -b * c / (a * a + b * b), 1)
  let P = add(P0, scale(-0, d))
  let v = scale(0.8, d)
  let L = 1.6 // half-width of the drawn patch of w = 1
  let box = (p => calc.abs(p.at(0)) - L, p => calc.abs(p.at(1)) - L)
  let (far, near) = sides(n, ..line-span-cam)
  let col = luma(200).transparentize(35%)
  let flat(half) = plane-patch(
    (1, 0, 0),
    (0, 1, 0),
    origin: (0, 0, 1),
    us: (-L, L),
    vs: (-L, L),
    n: 12,
    clip: half,
    fill: col,
    stroke: 0.3pt + col,
  )

  view(..line-span-cam, flat(far))
  view(..line-span-cam, plane-patch(e1, e2, us: (-0.3, 1.7), vs: (-1.5, 1.5), n: 14, keep: p => p.at(2) <= 1.5))
  view(..line-span-cam, flat(near))
  view(..line-span-cam, sorted: false, {
    let pts = lin(60, -4, 4).map(s => add(P0, scale(s, d))).filter(p => box.all(f => f(p) <= 0))
    curve3d(pts, stroke: hyp-red + 1.2pt)
    content(V((L, -L, 1)), text(size: 8pt)[$w = 1$], anchor: "north-west", padding: 0.05)
    line-span-labels(P, v, hyp-red)
  })
})

#let line-span-hyperboloid() = canvas(length: 1.3cm, {
  import draw: circle, content, line
  let n = line-span-n
  let (e1, e2) = basis(n)
  let R = 1.8 // rim of the sheet
  let tR = calc.sqrt(1 + R * R)
  let (geo, M, W) = geodesic-of(n)
  // P = γ(u0), and its unit tangent v = γ'(u0): <P, P> = -1, <P, v> = 0, <v, v> = 1.
  let u0 = 0
  let P = geo(u0)
  let v = add(scale(calc.sinh(u0), M), scale(calc.cosh(u0), W))
  let (far, near) = sides(n, ..line-span-cam)
  let col = hyp-green.lighten(60%).transparentize(30%)
  let half-sheet(half) = sheet(R: R, clip: half, fill: col)

  view(..line-span-cam, half-sheet(far))
  view(..line-span-cam, plane-patch(e1, e2, us: (-0.3, 2.5), vs: (-1.5, 1.5), n: 16, clip: cylinder(R, -1, tR)))
  // view(..line-span-cam, half-sheet(near))
  view(..line-span-cam, sorted: false, {
    curve3d(lin(120, -3, 3).map(geo).filter(within(R)), stroke: hyp-red + 1.2pt)
    // content(V((-R, 0, tR)), text(size: 8pt)[$H^2$], anchor: "east", padding: 0.08)
    line-span-labels(P, v, hyp-red)
  })
})

#let line-span = grid(
  columns: 2,
  column-gutter: 1.5em,
  align: bottom,
  prerendered("line-span-euclidean"), prerendered("line-span-hyperboloid"),
)

// Circles and horocycles as affine planes cutting the sheet (redrawn from hyperboloid.svgz,
// third panel added for the horocycle). Each panel is the plane <X, N> = k, i.e. the
// Euclidean plane (x_N, y_N, -t_N) . X = k, with its curve on the sheet in red and N in blue:
//   1. the circle of radius r about C = (0, 0, 1): <X, C> = -cosh r, a horizontal plane;
//   2. the same circle boosted along x, about C = (sinh s, 0, cosh s);
//   3. the limit of that boost, a horocycle: <X, L> = -1 with L = a (-1, 0, 1) light-like.
#let circles-cam = (x: 20deg, y: 30deg)

#let circle-panel(N, k, curve, label, R: 2) = canvas(length: 1.1cm, {
  import draw: content, line
  let n = (N.at(0), N.at(1), -N.at(2)) // Euclidean normal of <X, N> = k
  let (e1, e2) = if n.at(0) == 0 and n.at(1) == 0 { ((1, 0, 0), (0, 1, 0)) } else { basis(n) }
  let (far, near) = sides(n, k: k, ..circles-cam)
  // A rectangle in the plane around the visible part of the curve, with a margin m.
  let curve = curve.filter(within(R))
  let origin = scale(1 / curve.len(), curve.fold((0, 0, 0), add)) // lies in the plane
  let coords(e) = curve.map(p => dot(add(p, scale(-1, origin)), e))
  let m = 0.35
  let range-of(e) = (calc.min(..coords(e)) - m, calc.max(..coords(e)) + m)

  view(..circles-cam, sheet(R: R, clip: far))
  view(..circles-cam, plane-patch(e1, e2, origin: origin, us: range-of(e1), vs: range-of(e2), n: 12))
  view(..circles-cam, sheet(R: R, clip: near))
  view(..circles-cam, sorted: false, {
    curve3d(curve, stroke: hyp-red + 1.2pt)
  })
})

// The circle of radius r about C = (sinh s, 0, cosh s): cosh(r) C + sinh(r) (cos θ E_1 + sin θ E_2),
// with E_1 = (cosh s, 0, sinh s), E_2 = (0, 1, 0) Lorentz orthonormal at C.
#let boosted-circle(s, r) = {
  let C = (calc.sinh(s), 0, calc.cosh(s))
  let E1 = (calc.cosh(s), 0, calc.sinh(s))
  let pts = lin(96, 0, 2 * calc.pi).map(a => add(
    scale(calc.cosh(r), C),
    scale(calc.sinh(r), add(scale(calc.cos(a), E1), (0, calc.sin(a), 0))),
  ))
  circle-panel(C, -calc.cosh(r), pts, $C$)
}

// The horocycle <X, L> = -1, L = a (-1, 0, 1): x + w = 1 / a and w - x = a (1 + y^2).
#let horocycle(a) = {
  let pts = lin(120, -3, 3).map(y => {
    let (p, m) = (1 / a, a * (1 + y * y))
    ((p - m) / 2, y, (p + m) / 2)
  })
  circle-panel((-a, 0, a), -1, pts, $L$)
}

#let circles = grid(
  columns: 3,
  column-gutter: 1em,
  align: bottom,
  ..range(1, 4).map(i => prerendered("circles-" + str(i))),
)

// The panels of `circles`, rendered by figures/render.typ.
#let circles-panels = (() => boosted-circle(0, 0.9), () => boosted-circle(-0.6, 0.7), () => horocycle(1.4))
