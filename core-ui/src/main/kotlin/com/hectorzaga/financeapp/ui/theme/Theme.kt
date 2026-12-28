package com.hectorzaga.financeapp.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinanceAppTheme(
    customAccent: Color? = null,
    darkTheme: Boolean = true,
    pureBlackBackground: Boolean = false,
    content: @Composable () -> Unit
) {
    val contrastReferenceSurface = when {
        darkTheme && pureBlackBackground -> Color(0xFF0E0E0E)
        darkTheme -> SurfaceCard
        else -> SurfaceCardLight
    }

    val rawAccent = customAccent ?: ElectricBlue
    val activeAccent = AccentContrastUtils.resolveAccessibleAccent(
        rawAccent = rawAccent,
        darkTheme = darkTheme,
        surfaceColor = contrastReferenceSurface
    )
    val activeOnAccent = AccentContrastUtils.pickContrastingOnColor(activeAccent)
    val activeAccentContent = AccentContrastUtils.resolveReadableAccentContent(
        accent = activeAccent,
        darkTheme = darkTheme,
        surfaceColor = contrastReferenceSurface
    )
    val activeAccentOutline = AccentContrastUtils.resolveAccentOutline(
        accent = activeAccent,
        darkTheme = darkTheme,
        surfaceColor = contrastReferenceSurface
    )
    val lowSurfaceContrast = AccentContrastUtils.isLowSurfaceContrast(
        accent = activeAccent,
        surfaceColor = contrastReferenceSurface
    )
    val softTintBase = if (lowSurfaceContrast) activeAccentOutline else activeAccent
    val activeAccentSoft = softTintBase.copy(alpha = if (darkTheme) 0.22f else 0.15f)

    val customColors = if (darkTheme) {
        FinanceCustomColors(
            canvas = if (pureBlackBackground) OledBlack else CanvasDark,
            surfaceCard = if (pureBlackBackground) Color(0xFF0E0E0E) else SurfaceCard,
            surfaceElevated = SurfaceElevated,
            outlineGhost = OutlineGhost,
            textPrimary = TextPrimary,
            textMuted = TextMuted,
            accent = activeAccent,
            onAccent = activeOnAccent,
            accentSoft = activeAccentSoft,
            accentContent = activeAccentContent,
            accentOutline = activeAccentOutline,
            hasLowSurfaceContrast = lowSurfaceContrast,
            isDarkTheme = true,
            positive = PositiveGreen,
            positiveSoft = PositiveGreenSoft,
            pending = PendingAmber,
            pendingSoft = PendingAmberSoft,
            negative = NegativeRed,
            negativeSoft = NegativeRedSoft,
            negativeBorder = NegativeRedBorder
        )
    } else {
        FinanceCustomColors(
            canvas = CanvasLight,
            surfaceCard = SurfaceCardLight,
            surfaceElevated = SurfaceElevatedLight,
            outlineGhost = OutlineGhostLight,
            textPrimary = TextPrimaryLight,
            textMuted = TextMutedLight,
            accent = activeAccent,
            onAccent = activeOnAccent,
            accentSoft = activeAccentSoft,
            accentContent = activeAccentContent,
            accentOutline = activeAccentOutline,
            hasLowSurfaceContrast = lowSurfaceContrast,
            isDarkTheme = false,
            positive = PositiveGreenLight,
            positiveSoft = PositiveGreenSoftLight,
            pending = PendingAmberLight,
            pendingSoft = PendingAmberSoftLight,
            negative = NegativeRedLight,
            negativeSoft = NegativeRedSoftLight,
            negativeBorder = NegativeRedBorderLight
        )
    }

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = activeAccent,
            onPrimary = activeOnAccent,
            primaryContainer = activeAccentSoft,
            onPrimaryContainer = customColors.textPrimary,
            background = customColors.canvas,
            onBackground = customColors.textPrimary,
            surface = customColors.surfaceCard,
            onSurface = customColors.textPrimary,
            surfaceVariant = customColors.surfaceElevated,
            onSurfaceVariant = customColors.textMuted,
            outline = customColors.outlineGhost,
            outlineVariant = OutlineVariant,
            error = NegativeRed,
            onError = Color.Black
        )
    } else {
        lightColorScheme(
            primary = activeAccent,
            onPrimary = activeOnAccent,
            primaryContainer = activeAccentSoft,
            onPrimaryContainer = customColors.textPrimary,
            background = customColors.canvas,
            onBackground = customColors.textPrimary,
            surface = customColors.surfaceCard,
            onSurface = customColors.textPrimary,
            surfaceVariant = customColors.surfaceElevated,
            onSurfaceVariant = customColors.textMuted,
            outline = customColors.outlineGhost,
            outlineVariant = OutlineVariantLight,
            error = NegativeRedLight,
            onError = Color.White
        )
    }

    val rippleConfig = remember(customColors.textPrimary) {
        RippleConfiguration(
            color = customColors.textPrimary,
            rippleAlpha = RippleAlpha(
                draggedAlpha = 0.16f,
                focusedAlpha = 0.12f,
                hoveredAlpha = 0.08f,
                pressedAlpha = 0.12f
            )
        )
    }

    CompositionLocalProvider(
        LocalFinanceColors provides customColors,
        LocalContentColor provides customColors.textPrimary
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FinanceTypography
        ) {
            CompositionLocalProvider(
                LocalContentColor provides customColors.textPrimary,
                LocalRippleConfiguration provides rippleConfig,
                content = content
            )
        }
    }
}

object FinanceTheme {
    val colors: FinanceCustomColors
        @Composable
        get() = LocalFinanceColors.current

    val cardShape: RoundedCornerShape = RoundedCornerShape(16.dp)
    val inputShape: RoundedCornerShape = RoundedCornerShape(14.dp)

    @Composable
    fun outlinedTextFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        disabledContainerColor = Color.Transparent,
        errorContainerColor = Color.Transparent,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        focusedBorderColor = colors.accentContent,
        unfocusedBorderColor = colors.outlineGhost,
        focusedLabelColor = colors.accentContent,
        unfocusedLabelColor = colors.textMuted,
        cursorColor = colors.accentContent
    )

    @Composable
    fun filledButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
        containerColor = colors.accent,
        contentColor = colors.onAccent,
        disabledContainerColor = colors.surfaceElevated,
        disabledContentColor = colors.textMuted.copy(alpha = 0.55f)
    )

    @Composable
    fun filledButtonBorder(): BorderStroke? =
        if (colors.hasLowSurfaceContrast) BorderStroke(1.dp, colors.accentOutline) else null
}
