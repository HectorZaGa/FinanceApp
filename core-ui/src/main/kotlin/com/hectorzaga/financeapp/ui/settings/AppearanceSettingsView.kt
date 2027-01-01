// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hectorzaga.financeapp.domain.model.AppThemePreferences
import com.hectorzaga.financeapp.domain.model.ThemeMode
import com.hectorzaga.financeapp.ui.components.CustomColorPickerDialog
import com.hectorzaga.financeapp.ui.components.LanguageBottomSheet
import com.hectorzaga.financeapp.ui.theme.AccentContrastUtils
import com.hectorzaga.financeapp.ui.theme.FinanceTheme
import com.hectorzaga.financeapp.ui.theme.MonoSmall

private val presetColors = listOf(
    Color(0xFF3B82F6) to "#3B82F6", // Azul eléctrico
    Color(0xFFEF4444) to "#EF4444", // Rojo coral
    Color(0xFF10B981) to "#10B981", // Esmeralda
    Color(0xFF8B5CF6) to "#8B5CF6", // Violeta
    Color(0xFFEC4899) to "#EC4899", // Rosa
    Color(0xFFF59E0B) to "#F59E0B", // Ámbar
    Color(0xFF06B6D4) to "#06B6D4"  // Cian
)

/**
 * Clon fiel de `AppearanceSettingsView` de NFC Bridge:
 * Vista previa en vivo, Tema (Sistema/Claro/Oscuro) + OLED puro,
 * Color de acento (Material You, 7 presets, selector personalizado con contraste WCAG,
 * contraste automático) e Idioma de la aplicación.
 */
@Composable
fun AppearanceSettingsView(
    prefs: AppThemePreferences,
    onBackClick: () -> Unit,
    onUpdatePrefs: ((AppThemePreferences) -> AppThemePreferences) -> Unit,
    modifier: Modifier = Modifier
) {
    var showLanguageSheet by rememberSaveable { mutableStateOf(false) }
    var showColorDialog by rememberSaveable { mutableStateOf(false) }

    val rawAccentColor = AccentContrastUtils.parseHexOrDefault(prefs.accentHex)
    val languageLabel = when (prefs.language) {
        "es" -> "Español"
        "en" -> "English"
        else -> "Sistema"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .navigationBarsPadding()
            .padding(bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        SettingsTopBar(
            title = "Apariencia",
            onBackClick = onBackClick
        )

        // 1. Vista previa en vivo
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionHeader(title = "VISTA PREVIA EN VIVO")

            Surface(
                color = FinanceTheme.colors.surfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, FinanceTheme.colors.outlineGhost),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Componentes de interfaz",
                            style = MaterialTheme.typography.labelMedium,
                            color = FinanceTheme.colors.textMuted
                        )
                        val effectiveHex = AccentContrastUtils.toHexRgb(FinanceTheme.colors.accent)
                        val hexDisplay = when {
                            prefs.dynamicColors -> "Material You"
                            prefs.adaptiveAccentContrast && AccentContrastUtils.colorsDiffer(FinanceTheme.colors.accent, rawAccentColor) ->
                                "${prefs.accentHex} → $effectiveHex"
                            else -> prefs.accentHex
                        }
                        Text(
                            text = hexDisplay,
                            style = MonoSmall,
                            color = FinanceTheme.colors.textMuted
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {},
                            shape = RoundedCornerShape(12.dp),
                            border = FinanceTheme.filledButtonBorder(),
                            colors = FinanceTheme.filledButtonColors()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalanceWallet,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Acción", fontSize = 13.sp)
                        }

                        Surface(
                            shape = RoundedCornerShape(9999.dp),
                            color = FinanceTheme.colors.accentSoft,
                            border = BorderStroke(1.dp, FinanceTheme.colors.accentOutline)
                        ) {
                            Text(
                                text = "ACTIVO",
                                color = FinanceTheme.colors.accentContent,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }

                        Switch(
                            checked = true,
                            onCheckedChange = {},
                            colors = FinanceTheme.switchColors()
                        )
                    }
                }
            }
        }

        // 2. Tema de la aplicación (Sistema, Claro, Oscuro) + OLED
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionHeader(title = "TEMA DE LA APLICACIÓN")

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ThemeOptionButton(
                    icon = Icons.Rounded.BrightnessAuto,
                    label = "Sistema",
                    selected = prefs.themeMode == ThemeMode.SYSTEM,
                    onClick = { onUpdatePrefs { it.copy(themeMode = ThemeMode.SYSTEM) } },
                    modifier = Modifier.weight(1f)
                )
                ThemeOptionButton(
                    icon = Icons.Rounded.LightMode,
                    label = "Claro",
                    selected = prefs.themeMode == ThemeMode.LIGHT,
                    onClick = { onUpdatePrefs { it.copy(themeMode = ThemeMode.LIGHT) } },
                    modifier = Modifier.weight(1f)
                )
                ThemeOptionButton(
                    icon = Icons.Rounded.DarkMode,
                    label = "Oscuro",
                    selected = prefs.themeMode == ThemeMode.DARK,
                    onClick = { onUpdatePrefs { it.copy(themeMode = ThemeMode.DARK) } },
                    modifier = Modifier.weight(1f)
                )
            }

            val isDarkActive = prefs.themeMode == ThemeMode.DARK ||
                (prefs.themeMode == ThemeMode.SYSTEM && isSystemInDarkTheme())
            AnimatedVisibility(
                visible = isDarkActive,
                enter = expandVertically(tween(180)) + fadeIn(tween(150)),
                exit = shrinkVertically(tween(160)) + fadeOut(tween(120))
            ) {
                Surface(
                    color = FinanceTheme.colors.surfaceCard,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, FinanceTheme.colors.outlineGhost),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SettingsSwitchRow(
                        title = "Fondo negro puro (OLED)",
                        description = "Usa negro absoluto #000000 para pantallas AMOLED.",
                        checked = prefs.pureBlackBackground,
                        onCheckedChange = { pure ->
                            onUpdatePrefs { it.copy(pureBlackBackground = pure) }
                        }
                    )
                }
            }
        }

        // 3. Color de acento
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionHeader(title = "COLOR DE ACENTO")

            Surface(
                color = FinanceTheme.colors.surfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, FinanceTheme.colors.outlineGhost),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Switch) {
                                onUpdatePrefs { it.copy(dynamicColors = !it.dynamicColors) }
                            }
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Colores dinámicos (Material You)",
                                style = MaterialTheme.typography.titleSmall,
                                color = FinanceTheme.colors.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Adapta los acentos al fondo de pantalla (Android 12+).",
                                style = MaterialTheme.typography.bodySmall,
                                color = FinanceTheme.colors.textMuted,
                                lineHeight = 16.sp
                            )
                        }

                        Switch(
                            checked = prefs.dynamicColors,
                            onCheckedChange = { enabled ->
                                onUpdatePrefs { it.copy(dynamicColors = enabled) }
                            },
                            colors = FinanceTheme.switchColors()
                        )
                    }

                    AnimatedVisibility(
                        visible = !prefs.dynamicColors,
                        enter = expandVertically(tween(180)) + fadeIn(tween(150)),
                        exit = shrinkVertically(tween(160)) + fadeOut(tween(120))
                    ) {
                        Column {
                            HorizontalDivider(color = FinanceTheme.colors.outlineGhost)

                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Text(
                                    text = "Color preestablecido o manual",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FinanceTheme.colors.textMuted
                                )

                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        presetColors.take(4).forEach { (color, hex) ->
                                            ColorSwatchCircle(
                                                color = color,
                                                selected = !prefs.dynamicColors && prefs.accentHex.equals(hex, ignoreCase = true),
                                                onClick = {
                                                    onUpdatePrefs { state ->
                                                        val updatedRecents = (listOf(hex) + state.recentColors.filterNot { it.equals(hex, ignoreCase = true) }).take(5)
                                                        state.copy(accentHex = hex, dynamicColors = false, recentColors = updatedRecents)
                                                    }
                                                }
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        presetColors.drop(4).forEach { (color, hex) ->
                                            ColorSwatchCircle(
                                                color = color,
                                                selected = !prefs.dynamicColors && prefs.accentHex.equals(hex, ignoreCase = true),
                                                onClick = {
                                                    onUpdatePrefs { state ->
                                                        val updatedRecents = (listOf(hex) + state.recentColors.filterNot { it.equals(hex, ignoreCase = true) }).take(5)
                                                        state.copy(accentHex = hex, dynamicColors = false, recentColors = updatedRecents)
                                                    }
                                                }
                                            )
                                        }

                                        // Botón selector personalizado
                                        val isCustomSelected = !prefs.dynamicColors &&
                                            presetColors.none { (_, hex) -> prefs.accentHex.equals(hex, ignoreCase = true) }
                                        val customColor = FinanceTheme.colors.accent
                                        val onCustomColor = AccentContrastUtils.pickContrastingOnColor(customColor)
                                        val customContrast = AccentContrastUtils.contrastRatio(customColor, FinanceTheme.colors.surfaceCard)
                                        val customBorderColor = when {
                                            isCustomSelected && customContrast < 1.8f -> FinanceTheme.colors.textPrimary
                                            isCustomSelected -> onCustomColor
                                            else -> FinanceTheme.colors.outlineGhost
                                        }

                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(if (isCustomSelected) customColor else FinanceTheme.colors.surfaceElevated)
                                                .border(
                                                    width = if (isCustomSelected) 2.5.dp else 1.dp,
                                                    color = customBorderColor,
                                                    shape = CircleShape
                                                )
                                                .clickable { showColorDialog = true },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Colorize,
                                                contentDescription = "Color personalizado",
                                                tint = if (isCustomSelected) onCustomColor else FinanceTheme.colors.textPrimary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = FinanceTheme.colors.outlineGhost)
                            SettingsSwitchRow(
                                title = "Contraste automático del acento",
                                description = "Ajusta la luminosidad WCAG 2.1 si el color elegido es poco legible sobre el tema activo.",
                                checked = prefs.adaptiveAccentContrast,
                                onCheckedChange = { adaptive ->
                                    onUpdatePrefs { it.copy(adaptiveAccentContrast = adaptive) }
                                }
                            )
                        }
                    }
                }
            }
        }

        // 4. Idioma de la aplicación
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionHeader(title = "IDIOMA")

            Surface(
                color = FinanceTheme.colors.surfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, FinanceTheme.colors.outlineGhost),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { showLanguageSheet = true }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(FinanceTheme.colors.surfaceElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Translate,
                                contentDescription = null,
                                tint = FinanceTheme.colors.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Idioma de la aplicación",
                                style = MaterialTheme.typography.titleSmall,
                                color = FinanceTheme.colors.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Selecciona español, inglés o el idioma del sistema.",
                                style = MaterialTheme.typography.bodySmall,
                                color = FinanceTheme.colors.textMuted
                            )
                        }
                    }

                    Surface(
                        color = FinanceTheme.colors.surfaceElevated,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, FinanceTheme.colors.outlineGhost)
                    ) {
                        Text(
                            text = languageLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = FinanceTheme.colors.textPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }

    if (showColorDialog) {
        CustomColorPickerDialog(
            initialColor = rawAccentColor,
            recentColors = prefs.recentColors,
            onColorSelected = { color ->
                val hex = AccentContrastUtils.toHexRgb(color)
                onUpdatePrefs { state ->
                    val updatedRecents = (listOf(hex) + state.recentColors.filterNot { it.equals(hex, ignoreCase = true) }).take(5)
                    state.copy(accentHex = hex, dynamicColors = false, recentColors = updatedRecents)
                }
                showColorDialog = false
            },
            onDismissRequest = { showColorDialog = false }
        )
    }

    if (showLanguageSheet) {
        LanguageBottomSheet(
            currentLanguageCode = prefs.language,
            onLanguageSelected = { lang ->
                onUpdatePrefs { it.copy(language = lang) }
            },
            onDismissRequest = { showLanguageSheet = false }
        )
    }
}

@Composable
private fun ThemeOptionButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        color = if (selected) FinanceTheme.colors.accentSoft else FinanceTheme.colors.surfaceCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (selected) FinanceTheme.colors.accentOutline else FinanceTheme.colors.outlineGhost
        )
    ) {
        Column(
            modifier = Modifier.padding(vertical = 16.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) FinanceTheme.colors.accentContent else FinanceTheme.colors.textMuted,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) FinanceTheme.colors.textPrimary else FinanceTheme.colors.textMuted,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}

@Composable
private fun ColorSwatchCircle(
    color: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    val swatchOnColor = AccentContrastUtils.pickContrastingOnColor(color)
    val swatchContrast = AccentContrastUtils.contrastRatio(color, FinanceTheme.colors.surfaceCard)
    val unselectedBorderColor = if (swatchContrast < 1.8f) {
        FinanceTheme.colors.textMuted.copy(alpha = 0.55f)
    } else {
        FinanceTheme.colors.outlineGhost.copy(alpha = 0.65f)
    }

    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(color)
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) {
                    if (swatchContrast < 1.8f) FinanceTheme.colors.textPrimary else swatchOnColor
                } else {
                    unselectedBorderColor
                },
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = swatchOnColor,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
