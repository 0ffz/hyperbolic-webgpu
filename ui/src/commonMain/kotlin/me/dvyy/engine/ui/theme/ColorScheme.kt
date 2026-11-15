package me.dvyy.engine.ui.theme

import io.ygdrasil.webgpu.Color
import me.dvyy.engine.ui.Colors
import me.dvyy.engine.ui.layout.ButtonColors

class ColorScheme(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val inversePrimary: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiary: Color,
    val onTertiary: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    val background: Color,
    val onBackground: Color,
    val surface: Color,
    val onSurface: Color,
    val surfaceVariant: Color,
    val onSurfaceVariant: Color,
    val surfaceTint: Color = primary,
    val inverseSurface: Color,
    val inverseOnSurface: Color,
    val error: Color,
    val onError: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val outline: Color,
    val outlineVariant: Color,
    val scrim: Color,
    val surfaceBright: Color,
    val surfaceDim: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val surfaceContainerHighest: Color,
    val surfaceContainerLow: Color,
    val surfaceContainerLowest: Color,
) {
    val disabledContainerOpacity = 0.1
    val disabledLabelTextOpacity = 0.38

    fun disabledContainer(color: Color) = color.copy(a = disabledContainerOpacity)
    fun disabledContent(color: Color) = color.copy(a = disabledLabelTextOpacity)

    val iconButton = ButtonColors(Colors.transparent, onSurface, Colors.transparent, disabledContent(onSurface))
    val primaryButton = ButtonColors(primary, onPrimary, disabledContainer(onSurface), disabledContent(onSurface))
    val primarySurfaceButton = ButtonColors(primaryContainer, onPrimaryContainer, disabledContainer(onSurface), disabledContent(onSurface))
    val secondaryButton = ButtonColors(secondary, onSecondary, disabledContainer(onSurface), disabledContent(onSurface))
    val secondaryContainerButton = ButtonColors(secondaryContainer, onSecondaryContainer, disabledContainer(onSurface), disabledContent(onSurface))
}