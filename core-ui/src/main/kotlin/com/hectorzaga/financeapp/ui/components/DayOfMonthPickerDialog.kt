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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
 * Selector modal visual de día(s) del mes (1–31) con estética FinanceTheme.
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

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = FinanceTheme.colors.surfaceCard,
            border = BorderStroke(1.dp, FinanceTheme.colors.outlineGhost),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = FinanceTheme.colors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = FinanceTheme.colors.textMuted
                    )
                }

                HorizontalDivider(color = FinanceTheme.colors.outlineGhost)

                // Cuadrícula 5 filas x 7 columnas = días 1..31
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (row in 0 until 5) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            for (col in 0 until 7) {
                                val day = row * 7 + col + 1
                                if (day <= 31) {
                                    val isSelected = day in selectedDays
                                    DayCell(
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
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                Text(
                    text = if (selectedDays.isEmpty()) {
                        "Selecciona ${if (maxSelections == 2) "2 días" else "un día"} del mes."
                    } else if (maxSelections == 2) {
                        "Días elegidos: ${selectedDays.joinToString(" y ")} de cada mes"
                    } else {
                        "Día elegido: ${selectedDays.first()} de cada mes"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = FinanceTheme.colors.accentContent
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = FinanceTheme.inputShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancelar")
                    }
                    Button(
                        onClick = { onConfirm(selectedDays.sorted()) },
                        enabled = isReady,
                        colors = FinanceTheme.filledButtonColors(),
                        border = FinanceTheme.filledButtonBorder(),
                        shape = FinanceTheme.inputShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Aceptar")
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    day: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = if (selected) FinanceTheme.colors.accent else FinanceTheme.colors.surfaceElevated
    val textColor = if (selected) FinanceTheme.colors.onAccent else FinanceTheme.colors.textPrimary
    val borderColor = if (selected && FinanceTheme.colors.hasLowSurfaceContrast) {
        FinanceTheme.colors.accentOutline
    } else {
        Color.Transparent
    }

    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .then(
                if (borderColor != Color.Transparent) {
                    Modifier.border(1.dp, borderColor, RoundedCornerShape(10.dp))
                } else Modifier
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = day.toString(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = textColor,
            textAlign = TextAlign.Center
        )
    }
}
