package me.dvyy.hyperbolic.ui

import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.components.foundation.surface
import me.dvyy.engine.ui.layout.Fill
import me.dvyy.engine.ui.layout.dp

fun GUI.horizontalDivider() = surface(width = Fill, height = 2.dp, color = theme.surfaceContainerHighest) {}