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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val monthPillFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale("es", "PE"))
private val shortMonthLabels = listOf(
    "Ene", "Feb", "Mar", "Abr",
    "May", "Jun", "Jul", "Ago",
    "Set", "Oct", "Nov", "Dic"
)

/**
 * Navegador de mes activo:
 * - Solo muestra `<` si existe un mes activo anterior al actual.
 * - Solo muestra `>` si existe un mes activo posterior al actual.
 * - El badge central (`Diciembre 2026`) abre el selector modal de Mes/Año.
 */
@Composable
fun ActiveMonthNavigator(
    selectedMonth: YearMonth,
    activeMonths: List<YearMonth>,
    onSelectActiveMonth: (YearMonth) -> Unit,
    onOpenPicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sorted = remember(activeMonths) { activeMonths.distinct().sorted() }
    val prevActive = remember(sorted, selectedMonth) { sorted.lastOrNull { it.isBefore(selectedMonth) } }
    val nextActive = remember(sorted, selectedMonth) { sorted.firstOrNull { it.isAfter(selectedMonth) } }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (prevActive != null) {
            IconButton(
                onClick = { onSelectActiveMonth(prevActive) },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChevronLeft,
                    contentDescription = "Mes activo anterior",
                    tint = FinanceTheme.colors.textMuted
                )
            }
        }

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(FinanceTheme.colors.positiveSoft)
                .clickable(onClick = onOpenPicker)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.CalendarMonth,
                contentDescription = null,
                tint = FinanceTheme.colors.positive,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = selectedMonth.format(monthPillFormatter).replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = FinanceTheme.colors.positive,
                maxLines = 1
            )
        }

        if (nextActive != null) {
            IconButton(
                onClick = { onSelectActiveMonth(nextActive) },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Mes activo siguiente",
                    tint = FinanceTheme.colors.textMuted
                )
            }
        }
    }
}

private enum class PickerViewMode {
    MONTHS,
    YEARS
}

/**
 * Selector modal de Mes y Año con estilo coherente con FinanceTheme:
 * - Vista de Meses: arriba el año con flechas `< 2026 >` (clickeable para cambiar a años) y abajo cuadrícula 3x4 de los 12 meses.
 * - Vista de Años: arriba el período de 12 años con flechas `< 2021 – 2032 >` y abajo cuadrícula 3x4 de años.
 */
@Composable
fun MonthYearPickerDialog(
    selectedMonth: YearMonth,
    activeMonths: Set<YearMonth>,
    onDismiss: () -> Unit,
    onSelectMonth: (YearMonth) -> Unit
) {
    var viewMode by remember { mutableStateOf(PickerViewMode.MONTHS) }
    var displayYear by remember(selectedMonth) { mutableIntStateOf(selectedMonth.year) }
    var periodStartYear by remember(selectedMonth) {
        mutableIntStateOf((selectedMonth.year / 12) * 12)
    }

    val activeYears = remember(activeMonths) { activeMonths.map { it.year }.toSet() }
    val currentCalendarMonth = remember { YearMonth.now() }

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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header con flechas + botón de Año o Período
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            if (viewMode == PickerViewMode.MONTHS) {
                                displayYear -= 1
                            } else {
                                periodStartYear -= 12
                            }
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(FinanceTheme.colors.surfaceElevated)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronLeft,
                            contentDescription = "Anterior",
                            tint = FinanceTheme.colors.textPrimary
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(FinanceTheme.colors.surfaceElevated)
                            .clickable {
                                if (viewMode == PickerViewMode.MONTHS) {
                                    periodStartYear = (displayYear / 12) * 12
                                    viewMode = PickerViewMode.YEARS
                                } else {
                                    viewMode = PickerViewMode.MONTHS
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (viewMode == PickerViewMode.MONTHS) {
                                displayYear.toString()
                            } else {
                                "$periodStartYear – ${periodStartYear + 11}"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = FinanceTheme.colors.textPrimary
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = FinanceTheme.colors.accentContent,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            if (viewMode == PickerViewMode.MONTHS) {
                                displayYear += 1
                            } else {
                                periodStartYear += 12
                            }
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(FinanceTheme.colors.surfaceElevated)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Siguiente",
                            tint = FinanceTheme.colors.textPrimary
                        )
                    }
                }

                HorizontalDivider(color = FinanceTheme.colors.outlineGhost)

                if (viewMode == PickerViewMode.MONTHS) {
                    // Cuadrícula 4 filas x 3 columnas = 12 meses
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (row in 0 until 4) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                for (col in 0 until 3) {
                                    val monthNumber = row * 3 + col + 1
                                    val ym = YearMonth.of(displayYear, monthNumber)
                                    val isSelected = ym == selectedMonth
                                    val isActive = ym in activeMonths
                                    val isCurrentCalendar = ym == currentCalendarMonth

                                    PickerGridCell(
                                        label = shortMonthLabels[monthNumber - 1],
                                        isSelected = isSelected,
                                        hasDataDot = isActive,
                                        isHighlightedBorder = isCurrentCalendar && !isSelected,
                                        onClick = { onSelectMonth(ym) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Cuadrícula 4 filas x 3 columnas = 12 años del período
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (row in 0 until 4) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                for (col in 0 until 3) {
                                    val yearValue = periodStartYear + row * 3 + col
                                    val isSelected = yearValue == displayYear
                                    val hasActive = yearValue in activeYears
                                    val isCurrentYear = yearValue == currentCalendarMonth.year

                                    PickerGridCell(
                                        label = yearValue.toString(),
                                        isSelected = isSelected,
                                        hasDataDot = hasActive,
                                        isHighlightedBorder = isCurrentYear && !isSelected,
                                        onClick = {
                                            displayYear = yearValue
                                            viewMode = PickerViewMode.MONTHS
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Leyenda + botón Cerrar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(FinanceTheme.colors.positive)
                        )
                        Text(
                            text = "Mes con período activo",
                            style = MaterialTheme.typography.labelMedium,
                            color = FinanceTheme.colors.textMuted
                        )
                    }

                    TextButton(onClick = onDismiss) {
                        Text("Cerrar")
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerGridCell(
    label: String,
    isSelected: Boolean,
    hasDataDot: Boolean,
    isHighlightedBorder: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = when {
        isSelected -> FinanceTheme.colors.accent
        hasDataDot -> FinanceTheme.colors.surfaceElevated
        else -> Color.Transparent
    }
    val textColor = when {
        isSelected -> FinanceTheme.colors.onAccent
        hasDataDot -> FinanceTheme.colors.textPrimary
        else -> FinanceTheme.colors.textMuted
    }
    val borderMod = when {
        isHighlightedBorder -> Modifier.border(1.dp, FinanceTheme.colors.accentOutline, RoundedCornerShape(12.dp))
        !isSelected && !hasDataDot -> Modifier.border(1.dp, FinanceTheme.colors.outlineGhost.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
        else -> Modifier
    }

    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .then(borderMod)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isSelected || hasDataDot) FontWeight.SemiBold else FontWeight.Medium,
                color = textColor,
                textAlign = TextAlign.Center
            )
            if (hasDataDot) {
                Spacer(modifier = Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) FinanceTheme.colors.onAccent else FinanceTheme.colors.positive)
                )
            }
        }
    }
}
