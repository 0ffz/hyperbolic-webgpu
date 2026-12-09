#import "/lib/template.typ": *

= 🚧 Hyperbolic translations and dragging shapes <topics:dragging-shapes>

You might be surprised by how long the reference page for the @ref:tool-move tool is.
The complexity comes in part from accounting for shapes defined in terms of other shapes, but more interesting are the problems introduced by hyperbolic space.

== Translations in Euclidean space

Dragging shapes on the 2D Euclidean plane is such a common operation on computer screens that it's easy to overlook what it's actually describing.
Other construction apps implement dragging, of course, but it's worth recognizing this is such a common operation that we see it anywhere from drawing tools like Photoshop, to tabs being organized in a web browser.
As it turns out, implementing this idea in hyperbolic space introduces some ambiguities.

When a user drags a shape on the screen, the result should feel like intuitively grabbing a shape in the real world and letting go of it with the cursor.
We can thus make an analogy: dragging your mouse from point $A$ to $B$ is like grabbing the shape physically at point $A$ then moving point $A$ to $B$ in Euclidean space. If we assume our object is rigid, we expect its size and shape to remain the same after the drag. Thus, we've restricted all possible transformations to just the isometries of Euclidean space.

Moreover, in most contexts it's pretty clear that a drag should _not_ induce a rotation or change orientation for the shape being dragged, so there's only one possible isometry: a translation defined by the vector from $A$ to $B$. Each frame, we can calculate this vector from the cursor's current and previous positions and update all the points on our shape by adding this vector to them.

== Problems introduced in hyperbolic space

Our idea to use an isometry maps pretty cleanly to hyperbolic space.