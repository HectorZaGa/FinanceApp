// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

object AccentContrastUtils {

    fun relativeLuminance(color: Color): Float {
        fun linearize(c: Float): Float =
            if (c <= 0.03928f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)
        return 0.2126f * linearize(color.red) +
            0.7152f * linearize(color.green) +
            0.0722f * linearize(color.blue)
    }

    fun contrastRatio(first: Color, second: Color): Float {
        val l1 = relativeLuminance(first)
        val l2 = relativeLuminance(second)
        return (max(l1, l2) + 0.05f) / (min(l1, l2) + 0.05f)
    }

    fun pickContrastingOnColor(background: Color): Color {
        val perceptualLuma = 0.299f * background.red + 0.587f * background.green + 0.114f * background.blue
        return if (perceptualLuma > 0.55f) Color(0xFF101211) else Color.White
    }

    fun isLowSurfaceContrast(accent: Color, surfaceColor: Color): Boolean =
        contrastRatio(accent, surfaceColor) < 1.85f

    fun resolveReadableAccentContent(
        accent: Color,
        darkTheme: Boolean,
        surfaceColor: Color
    ): Color {
        if (contrastRatio(accent, surfaceColor) >= 3.2f) return accent
        return solveHuePreservingContrast(accent, darkTheme, surfaceColor, 3.65f, 0.48f)
    }

    fun resolveAccentOutline(
        accent: Color,
        darkTheme: Boolean,
        surfaceColor: Color
    ): Color {
        if (contrastRatio(accent, surfaceColor) >= 2.8f) return accent
        return solveHuePreservingContrast(accent, darkTheme, surfaceColor, 2.95f, 0.38f)
    }

    fun resolveAccessibleAccent(
        rawAccent: Color,
        darkTheme: Boolean,
        surfaceColor: Color,
        minContrast: Float = 2.0f,
        targetContrast: Float = 4.2f
    ): Color {
        if (contrastRatio(rawAccent, surfaceColor) >= minContrast) return rawAccent
        val (h, s, origL) = rgbToHsl(rawAccent.red, rawAccent.green, rawAccent.blue)
        return solveLightnessForContrast(h, s, origL, darkTheme, surfaceColor, targetContrast)
    }

    fun toHexRgb(color: Color): String {
        val r = (color.red * 255f + 0.5f).toInt().coerceIn(0, 255)
        val g = (color.green * 255f + 0.5f).toInt().coerceIn(0, 255)
        val b = (color.blue * 255f + 0.5f).toInt().coerceIn(0, 255)
        return String.format("#%02X%02X%02X", r, g, b)
    }

    fun parseHexOrDefault(hex: String?, fallback: Color = ElectricBlue): Color {
        if (hex.isNullOrBlank()) return fallback
        return runCatching { Color(android.graphics.Color.parseColor(hex.trim())) }
            .getOrDefault(fallback)
    }

    fun colorsDiffer(a: Color, b: Color): Boolean =
        abs(a.red - b.red) > 0.02f || abs(a.green - b.green) > 0.02f || abs(a.blue - b.blue) > 0.02f

    private fun solveHuePreservingContrast(
        accent: Color,
        darkTheme: Boolean,
        surfaceColor: Color,
        targetContrast: Float,
        saturationScale: Float
    ): Color {
        val (h, s, origL) = rgbToHsl(accent.red, accent.green, accent.blue)
        val adjustedS = when {
            s <= 0.05f -> 0f
            !darkTheme && origL > 0.70f -> (s * saturationScale).coerceIn(0.16f, 0.44f)
            darkTheme && origL < 0.28f -> (s * saturationScale).coerceIn(0.16f, 0.48f)
            else -> s
        }
        return solveLightnessForContrast(h, adjustedS, origL, darkTheme, surfaceColor, targetContrast)
    }

    private fun solveLightnessForContrast(
        h: Float,
        s: Float,
        origL: Float,
        darkTheme: Boolean,
        surfaceColor: Color,
        targetContrast: Float
    ): Color {
        val effectiveTarget = targetContrast.coerceIn(1.5f, 12.0f)
        return if (!darkTheme) {
            var low = 0.0f
            var high = origL.coerceIn(0.0f, 1.0f)
            var best = hslToColor(h, s, low)
            if (contrastRatio(best, surfaceColor) < effectiveTarget) return best
            repeat(18) {
                val mid = (low + high) * 0.5f
                val candidate = hslToColor(h, s, mid)
                if (contrastRatio(candidate, surfaceColor) >= effectiveTarget) {
                    best = candidate
                    low = mid
                } else {
                    high = mid
                }
            }
            best
        } else {
            var low = origL.coerceIn(0.0f, 1.0f)
            var high = 1.0f
            var best = hslToColor(h, s, high)
            if (contrastRatio(best, surfaceColor) < effectiveTarget) return best
            repeat(18) {
                val mid = (low + high) * 0.5f
                val candidate = hslToColor(h, s, mid)
                if (contrastRatio(candidate, surfaceColor) >= effectiveTarget) {
                    best = candidate
                    high = mid
                } else {
                    low = mid
                }
            }
            best
        }
    }

    private fun rgbToHsl(r: Float, g: Float, b: Float): Triple<Float, Float, Float> {
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val l = (maxC + minC) * 0.5f
        val d = maxC - minC
        if (d <= 0.0001f) return Triple(0f, 0f, l)
        val s = if (l > 0.5f) d / (2f - maxC - minC) else d / (maxC + minC)
        val hRaw = when (maxC) {
            r -> (g - b) / d + (if (g < b) 6f else 0f)
            g -> (b - r) / d + 2f
            else -> (r - g) / d + 4f
        }
        val h = (hRaw / 6f).let { if (it < 0f) it + 1f else if (it > 1f) it - 1f else it }
        return Triple(h, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
    }

    private fun hslToColor(h: Float, s: Float, l: Float): Color {
        if (s <= 0.0001f) {
            val v = l.coerceIn(0f, 1f)
            return Color(v, v, v, 1f)
        }
        fun hueToRgb(p: Float, q: Float, tInput: Float): Float {
            var t = tInput
            if (t < 0f) t += 1f
            if (t > 1f) t -= 1f
            return when {
                t < 1f / 6f -> p + (q - p) * 6f * t
                t < 1f / 2f -> q
                t < 2f / 3f -> p + (q - p) * (2f / 3f - t) * 6f
                else -> p
            }
        }
        val q = if (l < 0.5f) l * (1f + s) else l + s - l * s
        val p = 2f * l - q
        return Color(
            hueToRgb(p, q, h + 1f / 3f).coerceIn(0f, 1f),
            hueToRgb(p, q, h).coerceIn(0f, 1f),
            hueToRgb(p, q, h - 1f / 3f).coerceIn(0f, 1f),
            1f
        )
    }
}
