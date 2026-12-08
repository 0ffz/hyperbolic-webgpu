package me.dvyy.hyperbolic.editor.tools

import androidx.collection.ObjectList
import androidx.collection.objectListOf
import me.dvyy.engine.ui.text.Lucide
import me.dvyy.engine.ui.text.LucideIcon

/** Tools selectable from the "Tools" section. */
enum class Tool(val icon: LucideIcon, val label: String) {
    Move(Lucide.Move, "Move"),
    Point(Lucide.CircleDot, "Point"),
    Midpoint(Lucide.CircleDot, "Midpoint"),
    Line(Lucide.Spline, "Line"),
    Segment(Lucide.Spline, "Segment"),
    Triangle(Lucide.TriangleRight, "Triangle"),
    Circle(Lucide.Circle, "Circle points"),
    Reflect(Lucide.MirrorRectangular, "Reflect"),
    Translate(Lucide.Move3D, "Translate"),
    Intersect(Lucide.SquaresIntersect, "Intersection"),
    Angle(Lucide.Angle, "Angle"),
    Area(Lucide.SquareDashed, "Area"),
    ;

    companion object {
        val toolPanel = listOf<Pair<Tool, ObjectList<Tool>>>(
            Move to objectListOf(),
            Point to objectListOf(Midpoint),
            Line to objectListOf(Segment),
            Triangle to objectListOf(),
            Circle to objectListOf(),
            Reflect to objectListOf(),
            Translate to objectListOf(),
            Intersect to objectListOf(),
            Angle to objectListOf(Area),
        )
    }
}
