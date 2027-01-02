// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.hectorzaga.financeapp.ui.theme.FinanceTheme

/**
 * Selector modal de día(s) del mes (1–31) inspirado en Material 3 DatePicker
 * (sin selector de mes, con días circulares limpios y ajuste automático en meses cortos).
 * - `maxSelections = 1`: elige un solo día (ej. mensual, anual).
 * - `maxSelections = 2`: elige dos días distintos (ej. quincenal: días 15 y 30).
 */
@Composable
fun DayOfMonthPickerDialog(
    title: String,
    subtitle: String,
    initialDays: List<Int>,
    maxSelections: Int = 1,
    onDismiss: () -> Unit,
    onConfirm: (List<Int>) -> Unit
) {
    var selectedDays by remember(initialDays, maxSelections) {
        mutableStateOf(
            initialDays
                .map { it.coerceIn(1, 31) }
                .distinct()
                .sorted()
                .take(maxSelections)
        )
    }

    val isReady = if (maxSelections == 2) selectedDays.size == 2 else selectedDays.size == 1
    val headlineText = when {
        selectedDays.isEmpty() -> if (maxSelections == 2) "Elige 2 días" else "Elige un día"
        maxSelections == 2 -> "Días ${selectedDays.joinToString(" y ")}"
        else -> "Día ${selectedDays.first()} de cada mes"
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = FinanceTheme.colors.surfaceCard,
            border = BorderStroke(1.dp, FinanceTheme.colors.outlineGhost),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Cabecera estilo Material3 DatePicker (eyebrow + título grande)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        color = FinanceTheme.colors.textMuted
                    )
                    Text(
                        text = headlineText,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Normal,
                        color = FinanceTheme.colors.textPrimary
                    )
                }

                HorizontalDivider(color = FinanceTheme.colors.outlineGhost)

                // Cuadrícula limpia de días circulares 1..31 (5 filas x 7 columnas)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (row in 0 until 5) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (col in 0 until 7) {
                                val day = row * 7 + col + 1
                                if (day <= 31) {
                                    val isSelected = day in selectedDays
                                    DayCircleCell(
                                        day = day,
                                        selected = isSelected,
                                        onClick = {
                                            selectedDays = if (maxSelections == 1) {
                                                listOf(day)
                                            } else {
                                                when {
                                                    day in selectedDays -> selectedDays - day
                                                    selectedDays.size < 2 -> (selectedDays + day).sorted()
                                                    else -> listOf(selectedDays.last(), day).sorted()
                                                }
                                            }
                                        }
                                    )
                                } else {
                                    Spacer(modifier = Modifier.size(40.dp))
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    val hasShortMonthRisk = selectedDays.any { it >= 29 }
                    Text(
                        text = if (hasShortMonthRisk) {
                            "En meses más cortos (ej. feb. 28/29 o meses de 30 días), se ajustará automáticamente al último día disponible."
                        } else {
                            subtitle
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = FinanceTheme.colors.textMuted,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }

                // Acciones alineadas a la derecha estilo Material3 DatePicker
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = "Cancelar",
                            color = FinanceTheme.colors.accentContent,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    TextButton(
                        onClick = { onConfirm(selectedDays.sorted()) },
                        enabled = isReady
                    ) {
                        Text(
                            text = "Aceptar",
                            color = if (isReady) FinanceTheme.colors.accentContent else FinanceTheme.colors.textMuted,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCircleCell(
    day: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bgColor = if (selected) FinanceTheme.colors.accent else Color.Transparent
    val textColor = if (selected) FinanceTheme.colors.onAccent else FinanceTheme.colors.textPrimary
    val borderColor = if (selected && FinanceTheme.colors.hasLowSurfaceContrast) {
        FinanceTheme.colors.accentOutline
    } else {
        Color.Transparent
    }

    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(bgColor)
            .then(
                if (borderColor != Color.Transparent) {
                    Modifier.border(1.dp, borderColor, CircleShape)
                } else Modifier
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = day.toString(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = textColor,
            textAlign = TextAlign.Center
        )
    }
}
