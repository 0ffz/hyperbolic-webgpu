#import "/lib/template.typ": *

= Constructing basic shapes

In this tutorial we'll get acquainted with the app interface and different tools.
By the end of it, we'll have built a straightedge and compass construction that finds the #link("https://en.wikipedia.org/wiki/Bisection#Perpendicular_line_segment_bisector")[perpendicular bisector] of a hyperbolic line segment.

== Getting started

Ensure you've completed the @howto:install guide and open up the app.

It should show a single hyperbolic line with points $A$ and $B$ by default.

The left sidebar holds the _construction panel_, it lists all the shapes defined in your construction.

#plain-note[Click "Clear" to start fresh.]

You can click "Undo" if you ever cleared something accidentally. Use `Ctrl+Z` and `Ctrl+Shift+Z` to undo/redo quickly with your keyboard.
#image("assets/basic-shapes/image-20261211-165752.webp")
== Selecting tools

To the right of the construction panel is the _tool panel_.
Some have extra options shown by clicking again.

#plain-note[
  Click "Line", then click it again.
]
You should see a menu with various lines open up.

#plain-note[
  From this menu, select "Segment".
]
#image("assets/basic-shapes/image-20261211-165326.webp")
The tool should appear selected in blue in the tool panel.
You can read about each tool in more detail in @ref:tools.

== Making the construction

Now, turn your attention to the circle near the center of the screen.
If you don't see one, make sure you have "Poincare Disk" selected in the top-left under "Model".

=== Creating a line segment

#plain-note[
  Click somewhere in the disk. You should see a point named $A$ appear.

  Click again somewhere else.
]

You should now see a blue arc and another point $B$ appear.
This arc is a hyperbolic line segment.
#image("assets/basic-shapes/image-20261211-170005.webp")
#plain-note[
  Drag the point $A$ around the disk.
]

When you bring it near the edges, notice how the arc starts to look like part of a circle.
Try dragging the line segment itself, you should see the segment and both points move all together.

#plain-note[
  Drag the segment somewhere near the center of the disk.
]

=== Creating circles

#plain-note[
  Back on the _tool panel_, click "Circle"

  Click the point $A$, then $B$. You should see one circle appear centered at $A$.
]
#image("assets/basic-shapes/image-20261211-170149.webp")
If you accidentally created another point, undo the circle and try clicking again.

#plain-note[
  Now, click on $B$, then $A$. You should see another circle, this time centered at $B$.
]
#image("assets/basic-shapes/image-20261211-170204.webp")
=== Colouring shapes

There's a lot of blue on screen now. Let's make the line a bit more visible.

#plain-note[
  Switch to the "Move" tool, then click on the line segment. It should appear selected now.
]
You might need to click a few times if you accidentally selected a circle instead.

Look at  the _construction panel_ now. You should see one the expressions $a = "lineSegment"(A, B)$ highlighted with a blue outline.
This helps you tell which expression you have selected right now.

#image("assets/basic-shapes/image-20261211-170235.webp")

#plain-note[
  Near the left of the selected expression, click on the blue rounded square.
]

You should see a colour panel pop up. It contains display option for this shape.
#image("assets/basic-shapes/image-20261211-174011.webp")
#plain-note[
  Click on the red rounded square in the popup. You should see the line turn red.
]
#image("assets/basic-shapes/image-20261211-170325.webp")
=== Finishing the construction

#plain-note[
  Select the "Intersect" tool in the _tool panel_.

  Click on one circle, then the other.
]

You should see two new points, $C, D$ appear. If you still see one circle highlighted, this just means you clicked some other shape. Try clicking on the second circle closer to its border.

#plain-note[
  Finally, select the "Line" tool, click on $C$, then $D$.
]

You have successfully constructed a perpendicular bisector for a line segment!

#image("assets/basic-shapes/image-20261211-170402.webp")

=== Cleaning up

We can make some shapes transparent to simplify the construction.

#plain-note[
  In the construction panel, change the colour of both circles and intersection points to be transparent
]

Your construction should look like this:
#image("assets/basic-shapes/image-20261211-173840.webp")
#image("assets/basic-shapes/image-20261211-173710.webp")
== Saving your construction

If you close the app now, you'll lose your construction. The _top bar_ in the top-left corner can help you save it for later.

#plain-note[
  Click "File" in the _top bar_.
  You should see a menu open up.

  Click "Save" in the menu.
]

This should open up a file picker. Try naming the construction and saving it somewhere on your computer.

To load the construction in the future, use "File > Load" the same way.