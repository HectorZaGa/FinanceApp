// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Superficies Oscuras (heredadas de NFC Bridge / Google Stitch)
val CanvasDark = Color(0xFF121212)
val SurfaceCard = Color(0xFF1E1E1E)
val SurfaceElevated = Color(0xFF262626)
val OutlineGhost = Color(0xFF313030)
val OutlineVariant = Color(0xFF474646)

// Tipografía Modo Oscuro
val TextPrimary = Color(0xFFF3F0EF)
val TextMuted = Color(0xFFADABAA)

// Superficies Claras
val CanvasLight = Color(0xFFF8F9FA)
val SurfaceCardLight = Color(0xFFFFFFFF)
val SurfaceElevatedLight = Color(0xFFECEEF2)
val OutlineGhostLight = Color(0xFFD8DCE3)
val OutlineVariantLight = Color(0xFFC5CAD4)

// Tipografía Modo Claro
val TextPrimaryLight = Color(0xFF121316)
val TextMutedLight = Color(0xFF5C606B)

// Acento Principal: Electric Blue
val ElectricBlue = Color(0xFF3B82F6)
val OnElectricBlue = Color(0xFF001A42)
val ElectricBlueSoft = Color(0xFF16243D)

// Señalización Semántica Financiera
val PositiveGreen = Color(0xFF22C55E)
val PositiveGreenLight = Color(0xFF16A34A)
val PositiveGreenSoft = Color(0xFF0F291A)
val PositiveGreenSoftLight = Color(0xFFDCFCE7)

val PendingAmber = Color(0xFFF59E0B)
val PendingAmberLight = Color(0xFFD97706)
val PendingAmberSoft = Color(0xFF2A1F0A)
val PendingAmberSoftLight = Color(0xFFFEF3C7)

val NegativeRed = Color(0xFFEF4444)
val NegativeRedLight = Color(0xFFDC2626)
val NegativeRedBorder = Color(0xFF991B1B)
val NegativeRedBorderLight = Color(0xFFFCA5A5)
val NegativeRedSoft = Color(0xFF2D1212)
val NegativeRedSoftLight = Color(0xFFFEE2E2)

val OledBlack = Color(0xFF000000)

@Immutable
data class FinanceCustomColors(
    val canvas: Color = CanvasDark,
    val surfaceCard: Color = SurfaceCard,
    val surfaceElevated: Color = SurfaceElevated,
    val outlineGhost: Color = OutlineGhost,
    val textPrimary: Color = TextPrimary,
    val textMuted: Color = TextMuted,
    val accent: Color = ElectricBlue,
    val onAccent: Color = OnElectricBlue,
    val accentSoft: Color = ElectricBlueSoft,
    val accentContent: Color = ElectricBlue,
    val accentOutline: Color = ElectricBlue,
    val hasLowSurfaceContrast: Boolean = false,
    val isDarkTheme: Boolean = true,
    val isDynamic: Boolean = false,
    val positive: Color = PositiveGreen,
    val positiveSoft: Color = PositiveGreenSoft,
    val pending: Color = PendingAmber,
    val pendingSoft: Color = PendingAmberSoft,
    val negative: Color = NegativeRed,
    val negativeSoft: Color = NegativeRedSoft,
    val negativeBorder: Color = NegativeRedBorder
)

val LocalFinanceColors = staticCompositionLocalOf { FinanceCustomColors() }
