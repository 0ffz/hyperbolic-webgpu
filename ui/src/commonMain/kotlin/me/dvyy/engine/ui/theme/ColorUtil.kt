package me.dvyy.engine.ui.theme

import io.ygdrasil.webgpu.Color
import kotlin.math.pow

fun srgbToLinear(c: Double): Double =
    if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)

/** Parses an sRGB hex string (`#RGB`, `#RRGGBB` or `#AARRGGBB`) into a linear-space [Color]. */
fun hexColor(value: Long): Color {
    return Color(
        srgbToLinear(((value shr 16) and 0xFF) / 255.0),
        srgbToLinear(((value shr 8) and 0xFF) / 255.0),
        srgbToLinear((value and 0xFF) / 255.0),
        ((value shr 24) and 0xFF) / 255.0,
    )
}

fun hexColor(hex: String): Color {
    val clean = hex.removePrefix("#").trim()
    val value = clean.toLong(16)

    return when (clean.length) {
        6 -> Color(
            srgbToLinear(((value shr 16) and 0xFF) / 255.0),
            srgbToLinear(((value shr 8) and 0xFF) / 255.0),
            srgbToLinear((value and 0xFF) / 255.0),
            1.0,
        )

        8 -> Color(
            srgbToLinear(((value shr 16) and 0xFF) / 255.0),
            srgbToLinear(((value shr 8) and 0xFF) / 255.0),
            srgbToLinear((value and 0xFF) / 255.0),
            ((value shr 24) and 0xFF) / 255.0,
        )

        3 -> Color(
            srgbToLinear((((value shr 8) and 0xF) * 17) / 255.0),
            srgbToLinear((((value shr 4) and 0xF) * 17) / 255.0),
            srgbToLinear(((value and 0xF) * 17) / 255.0),
            1.0,
        )

        else -> throw IllegalArgumentException("Invalid hex color length: $hex")
    }
}
