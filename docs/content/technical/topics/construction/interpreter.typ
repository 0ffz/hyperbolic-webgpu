#import "/lib/template.typ": *

= 🚧 A programming language for constructions

This application originally started with a simple construction system which could take shapes along predefined functions which could output new shapes.
Very quickly, I found myself running into design problems regarding how to display and configure _the transformations themselves_, as well as _their outputs_.

For instance, a Lorentz transform needs to both be declared (sometimes in terms of multiple matrices multiplied together), then _separately_ applied to shapes.
Other functions ended up needing many variants, like a circle defined in terms of a center point and radius, or a second point on its boundary.

== Why a full language?

Having a list of interpreted statements which could parse these things in-place in a single line would end up both simplifying the interface side, as well as the backend implementation. Doing the extra work up front to handle full expressions like this means we can follow in the footsteps of a well-studied field of computer science instead of building a bespoke system.

Transformations can now be declared and composed in one line: `M = boost(l, 1) * rot(pi/2)`, then applied separately in another declaration: `new = M(shape)`.
For circles, the main circle tool now emits `circle(A, dist(A, B))` when selecting two points, reusing the same function.

Letting users declare and reuse statements like this enables much more powerful constructions, however a few decisions were also made to keep the presentation simple to grasp for non-programmers.

== Designing the language

For the rest of this page, I'll assume some familiarity with programming language design and interpreters, focusing on specific decisions made for this project. The base design for the language syntax, as well as the backend implementation is heavily inspired by #link("https://craftinginterpreters.com/")[Crafting Interpreters]' lox language.

Where syntactical differences were introduced, they mostly come down to making the language more approachable to students in math which are not familiar with programming concepts. Key differences include:

- No `var` keyword, assignments are just `name = <value>`.
- Variables cannot be reassigned.
- Addition of tuples, in particular two pairs of numbers being recognized as a hyperbolic point like `(1, 1)`
- Destructuring syntax for operations that emit multiple outputs, _instead of_ typical arrays.

Perhaps the two most atypical are