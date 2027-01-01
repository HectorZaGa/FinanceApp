// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.hectorzaga.financeapp.domain.model.ApprovalStatus
import com.hectorzaga.financeapp.domain.rules.CsvExporter
import com.hectorzaga.financeapp.domain.rules.FinanceAnalytics
import com.hectorzaga.financeapp.domain.rules.StatsPeriodType
import com.hectorzaga.financeapp.ui.FinanceAppUiState
import com.hectorzaga.financeapp.ui.components.ActiveMonthNavigator
import com.hectorzaga.financeapp.ui.components.CategoryIconHelper
import com.hectorzaga.financeapp.ui.components.FinanceCard
import com.hectorzaga.financeapp.ui.components.MonthYearPickerDialog
import com.hectorzaga.financeapp.ui.components.SectionLabel
import com.hectorzaga.financeapp.ui.components.StatusPill
import com.hectorzaga.financeapp.ui.theme.FinanceTheme
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val statsRangeFmt = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale("es", "PE"))
private val statsShortMonthFmt = DateTimeFormatter.ofPattern("MMM yy", Locale("es", "PE"))
private val statsFullMonthFmt = DateTimeFormatter.ofPattern("MMMM yyyy", Locale("es", "PE"))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    uiState: FinanceAppUiState,
    onCreatePeriod: (YearMonth) -> Unit,
    onExportMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activeWorkspace = uiState.activeWorkspace ?: return
    val currency = activeWorkspace.currency
    val currentCalendarMonth = remember { YearMonth.now() }

    val activeMonths = remember(uiState.workspacePeriods, uiState.transactions, uiState.recurringOccurrences) {
        val set = linkedSetOf<YearMonth>()
        uiState.workspacePeriods.forEach { set += YearMonth.of(it.year, it.month) }
        uiState.transactions.forEach { set += YearMonth.from(LocalDate.ofEpochDay(it.occurredOnEpochDay)) }
        uiState.recurringOccurrences.forEach { set += YearMonth.from(LocalDate.ofEpochDay(it.dueDateEpochDay)) }
        set.filter { !it.isAfter(currentCalendarMonth) }.sorted()
    }
    val earliestActiveMonth = activeMonths.firstOrNull() ?: currentCalendarMonth

    var periodType by remember { mutableStateOf(StatsPeriodType.MONTH) }
    var anchorMonth by remember { mutableStateOf(currentCalendarMonth) }
    var showMonthPicker by remember { mutableStateOf(false) }
    var periodToConfirmCreate by remember { mutableStateOf<YearMonth?>(null) }
    var customStart by remember { mutableStateOf(LocalDate.now().withDayOfMonth(1)) }
    var customEnd by remember { mutableStateOf(LocalDate.now()) }
    var pickingStart by remember { mutableStateOf(false) }
    var pickingEnd by remember { mutableStateOf(false) }

    val range = remember(periodType, anchorMonth, customStart, customEnd) {
        FinanceAnalytics.computeDateRange(periodType, anchorMonth, customStart, customEnd)
    }

    val analytics = remember(range, uiState.transactions, uiState.recurringOccurrences, uiState.categories) {
        FinanceAnalytics.computePeriodAnalytics(
            range = range,
            transactions = uiState.transactions,
            occurrences = uiState.recurringOccurrences,
            categories = uiState.categories
        )
    }

    val categoriesById = remember(uiState.categories) { uiState.categories.associateBy { it.id } }
    val methodsById = remember(uiState.paymentMethods) { uiState.paymentMethods.associateBy { it.id } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Selector de tipo de período
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatsPeriodType.entries.forEach { type ->
                    FilterChip(
                        selected = periodType == type,
                        onClick = { periodType = type },
                        label = { Text(type.label) }
                    )
                }
            }
        }

        // Navegador del período o rango personalizado
        item {
            FinanceCard {
                if (periodType == StatsPeriodType.CUSTOM) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { pickingStart = true },
                            shape = FinanceTheme.inputShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(customStart.format(statsRangeFmt), maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { pickingEnd = true },
                            shape = FinanceTheme.inputShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(customEnd.format(statsRangeFmt), maxLines = 1)
                        }
                    }
                } else if (periodType == StatsPeriodType.MONTH) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Período",
                                style = MaterialTheme.typography.titleMedium,
                                color = FinanceTheme.colors.textPrimary
                            )
                            ActiveMonthNavigator(
                                selectedMonth = anchorMonth,
                                activeMonths = activeMonths,
                                onSelectActiveMonth = { anchorMonth = it },
                                onOpenPicker = { showMonthPicker = true }
                            )
                        }
                        Text(
                            text = "${range.start.format(statsRangeFmt)} — ${range.end.format(statsRangeFmt)} · ${analytics.approvedTransactionCount} movimiento(s) aprobado(s)",
                            style = MaterialTheme.typography.labelMedium,
                            color = FinanceTheme.colors.textMuted
                        )
                    }
                } else {
                    val prevAnchor = FinanceAnalytics.shiftAnchorMonth(periodType, anchorMonth, -1L)
                    val nextAnchor = FinanceAnalytics.shiftAnchorMonth(periodType, anchorMonth, 1L)
                    val prevRange = FinanceAnalytics.computeDateRange(periodType, prevAnchor, customStart, customEnd)
                    val nextRange = FinanceAnalytics.computeDateRange(periodType, nextAnchor, customStart, customEnd)
                    val canGoPrev = activeMonths.any { ym ->
                        !ym.atEndOfMonth().isBefore(prevRange.start) && !ym.atDay(1).isAfter(prevRange.end)
                    }
                    val canGoNext = !nextRange.start.isAfter(currentCalendarMonth.atEndOfMonth()) &&
                        activeMonths.any { ym ->
                            !ym.atEndOfMonth().isBefore(nextRange.start) && !ym.atDay(1).isAfter(nextRange.end)
                        }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { anchorMonth = prevAnchor },
                            enabled = canGoPrev
                        ) {
                            Icon(
                                Icons.Rounded.ChevronLeft,
                                contentDescription = "Período anterior",
                                tint = if (canGoPrev) FinanceTheme.colors.textPrimary else FinanceTheme.colors.outlineGhost
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${range.start.format(statsRangeFmt)} — ${range.end.format(statsRangeFmt)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = FinanceTheme.colors.textPrimary
                            )
                            Text(
                                text = "${analytics.approvedTransactionCount} movimiento(s) aprobado(s)",
                                style = MaterialTheme.typography.labelMedium,
                                color = FinanceTheme.colors.textMuted
                            )
                        }
                        IconButton(
                            onClick = { anchorMonth = nextAnchor },
                            enabled = canGoNext
                        ) {
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = "Período siguiente",
                                tint = if (canGoNext) FinanceTheme.colors.textPrimary else FinanceTheme.colors.outlineGhost
                            )
                        }
                    }
                }
            }
        }

        // Indicadores principales + ahorro
        item {
            FinanceCard {
                SectionLabel(text = "MOVIMIENTOS REALES DEL PERÍODO")
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatColumn("Ingresos", currency.formatCents(analytics.totalIncomeCents), FinanceTheme.colors.positive)
                    StatColumn("Gastos", currency.formatCents(analytics.totalExpenseCents), FinanceTheme.colors.negative)
                    StatColumn(
                        "Balance",
                        currency.formatCents(analytics.netBalanceCents),
                        if (analytics.netBalanceCents < 0L) FinanceTheme.colors.negative else FinanceTheme.colors.textPrimary,
                        alignEnd = true
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = FinanceTheme.colors.outlineGhost)
                Spacer(modifier = Modifier.height(12.dp))

                val savingsRate = analytics.savingsRatePercent
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Porcentaje de ahorro",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FinanceTheme.colors.textMuted
                    )
                    Text(
                        text = savingsRate?.let { String.format(Locale.US, "%.1f%%", it) } ?: "—",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = when {
                            savingsRate == null -> FinanceTheme.colors.textMuted
                            savingsRate >= 0f -> FinanceTheme.colors.positive
                            else -> FinanceTheme.colors.negative
                        }
                    )
                }
                if (savingsRate != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { (savingsRate / 100f).coerceIn(0f, 1f) },
                        color = if (savingsRate >= 0f) FinanceTheme.colors.positive else FinanceTheme.colors.negative,
                        trackColor = FinanceTheme.colors.surfaceElevated,
                        gapSize = 0.dp,
                        drawStopIndicator = {},
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Promedio mensual de gasto: ${currency.formatCents(analytics.averageMonthlyExpenseCents)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = FinanceTheme.colors.textMuted
                    )
                    Text(
                        text = "Diario: ${currency.formatCents(analytics.averageDailyExpenseCents)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = FinanceTheme.colors.textMuted
                    )
                }
            }
        }

        // Distinción clara: obligaciones pendientes vs pagos reales
        item {
            FinanceCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        SectionLabel(text = "OBLIGACIONES PENDIENTES EN EL PERÍODO")
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Separado de los gastos reales ya pagados.",
                            style = MaterialTheme.typography.labelMedium,
                            color = FinanceTheme.colors.textMuted
                        )
                    }
                    StatusPill(
                        text = currency.formatCents(analytics.pendingObligationsCents),
                        textColor = FinanceTheme.colors.pending,
                        backgroundColor = FinanceTheme.colors.pendingSoft
                    )
                }
            }
        }

        // Comparativa vs período anterior
        item {
            FinanceCard {
                SectionLabel(text = "COMPARATIVA VS. PERÍODO ANTERIOR")
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${analytics.comparison.previousRange.start.format(statsRangeFmt)} — ${analytics.comparison.previousRange.end.format(statsRangeFmt)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = FinanceTheme.colors.textMuted
                )
                Spacer(modifier = Modifier.height(10.dp))
                ComparisonRow(
                    label = "Ingresos",
                    previousValue = currency.formatCents(analytics.comparison.previousIncomeCents),
                    deltaPercent = analytics.comparison.incomeDeltaPercent,
                    positiveIsGood = true
                )
                Spacer(modifier = Modifier.height(8.dp))
                ComparisonRow(
                    label = "Gastos",
                    previousValue = currency.formatCents(analytics.comparison.previousExpenseCents),
                    deltaPercent = analytics.comparison.expenseDeltaPercent,
                    positiveIsGood = false
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Diferencia de balance",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FinanceTheme.colors.textMuted
                    )
                    Text(
                        text = currency.formatCents(analytics.comparison.balanceDeltaCents, showSign = true),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (analytics.comparison.balanceDeltaCents >= 0L) FinanceTheme.colors.positive else FinanceTheme.colors.negative
                    )
                }
            }
        }

        // Evolución mensual dentro del período
        if (analytics.monthlySeries.size > 1) {
            item {
                FinanceCard {
                    SectionLabel(text = "EVOLUCIÓN DEL PERÍODO")
                    Spacer(modifier = Modifier.height(10.dp))
                    val maxVal = analytics.monthlySeries
                        .flatMap { listOf(it.incomeCents, it.expenseCents) }
                        .maxOrNull()
                        ?.coerceAtLeast(1L) ?: 1L

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        analytics.monthlySeries.forEach { point ->
                            val label = point.yearMonth.format(statsShortMonthFmt).replaceFirstChar { it.uppercase() }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(label, style = MaterialTheme.typography.labelLarge, color = FinanceTheme.colors.textPrimary)
                                    Text(
                                        text = "Ing: ${FinanceAnalytics.formatCompactAmount(point.incomeCents)} · Gas: ${FinanceAnalytics.formatCompactAmount(point.expenseCents)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = FinanceTheme.colors.textMuted
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { (point.incomeCents.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f) },
                                    color = FinanceTheme.colors.accent,
                                    trackColor = FinanceTheme.colors.surfaceElevated,
                                    gapSize = 0.dp,
                                    drawStopIndicator = {},
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                )
                                LinearProgressIndicator(
                                    progress = { (point.expenseCents.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f) },
                                    color = FinanceTheme.colors.negative,
                                    trackColor = FinanceTheme.colors.surfaceElevated,
                                    gapSize = 0.dp,
                                    drawStopIndicator = {},
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                )
                            }
                        }
                    }
                }
            }
        }

        // Ranking de categorías con mayor gasto
        item {
            FinanceCard {
                SectionLabel(text = "CATEGORÍAS CON MAYOR GASTO")
                Spacer(modifier = Modifier.height(10.dp))
                if (analytics.topExpenseCategories.isEmpty()) {
                    Text(
                        text = "Sin gastos registrados en el período seleccionado.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FinanceTheme.colors.textMuted
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        analytics.topExpenseCategories.forEach { item ->
                            val catColor = CategoryIconHelper.parseColor(item.colorHex)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(catColor.copy(alpha = 0.22f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = CategoryIconHelper.iconFor(item.iconKey),
                                                contentDescription = null,
                                                tint = catColor,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                        Text(
                                            text = item.categoryName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = FinanceTheme.colors.textPrimary
                                        )
                                    }
                                    Text(
                                        text = "${currency.formatCents(item.amountCents)} (${String.format(Locale.US, "%.1f%%", item.sharePercent)})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = FinanceTheme.colors.textPrimary
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { (item.sharePercent / 100f).coerceIn(0f, 1f) },
                                    color = catColor,
                                    trackColor = FinanceTheme.colors.surfaceElevated,
                                    gapSize = 0.dp,
                                    drawStopIndicator = {},
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                )
                            }
                        }
                    }
                }
            }
        }

        // Exportación CSV
        item {
            Button(
                onClick = {
                    val periodTxs = uiState.transactions.filter {
                        it.approvalStatus == ApprovalStatus.APPROVED &&
                            it.occurredOnEpochDay in range.startEpochDay..range.endEpochDay
                    }
                    if (periodTxs.isEmpty()) {
                        onExportMessage("No hay movimientos aprobados en este período para exportar.")
                    } else {
                        val csv = CsvExporter.exportTransactionsCsv(
                            transactions = periodTxs,
                            currency = currency,
                            categoriesById = categoriesById,
                            methodsById = methodsById
                        )
                        shareCsvFile(
                            context = context,
                            workspaceName = activeWorkspace.name,
                            rangeLabel = "${range.start}_${range.end}",
                            csvContent = csv,
                            onError = onExportMessage
                        )
                    }
                },
                colors = FinanceTheme.filledButtonColors(),
                border = FinanceTheme.filledButtonBorder(),
                shape = FinanceTheme.inputShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Exportar reporte CSV del período")
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }

    if (pickingStart) {
        val initMillis = customStart.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val state = rememberDatePickerState(initialSelectedDateMillis = initMillis)
        DatePickerDialog(
            onDismissRequest = { pickingStart = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        customStart = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    pickingStart = false
                }) { Text("Aceptar") }
            },
            dismissButton = { TextButton(onClick = { pickingStart = false }) { Text("Cancelar") } }
        ) { DatePicker(state = state) }
    }

    if (pickingEnd) {
        val initMillis = customEnd.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val state = rememberDatePickerState(initialSelectedDateMillis = initMillis)
        DatePickerDialog(
            onDismissRequest = { pickingEnd = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        customEnd = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    pickingEnd = false
                }) { Text("Aceptar") }
            },
            dismissButton = { TextButton(onClick = { pickingEnd = false }) { Text("Cancelar") } }
        ) { DatePicker(state = state) }
    }

    if (showMonthPicker) {
        val activeMonthsSet = remember(activeMonths) { activeMonths.toSet() }
        MonthYearPickerDialog(
            selectedMonth = anchorMonth,
            activeMonths = activeMonthsSet,
            onDismiss = { showMonthPicker = false },
            onSelectMonth = { ym ->
                showMonthPicker = false
                if (!ym.isAfter(currentCalendarMonth)) {
                    if (ym in activeMonthsSet) {
                        anchorMonth = ym
                    } else {
                        periodToConfirmCreate = ym
                    }
                }
            }
        )
    }

    periodToConfirmCreate?.let { target ->
        val label = target.format(statsFullMonthFmt).replaceFirstChar { it.uppercase() }
        AlertDialog(
            onDismissRequest = { periodToConfirmCreate = null },
            containerColor = FinanceTheme.colors.surfaceCard,
            title = {
                Text(
                    text = "Crear período anterior",
                    style = MaterialTheme.typography.titleLarge,
                    color = FinanceTheme.colors.textPrimary
                )
            },
            text = {
                Text(
                    text = "¿Quieres crear el período de $label para registrar movimientos o gastos de ese mes? No se pueden crear meses futuros.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = FinanceTheme.colors.textMuted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreatePeriod(target)
                        anchorMonth = target
                        periodToConfirmCreate = null
                    },
                    colors = FinanceTheme.filledButtonColors(),
                    border = FinanceTheme.filledButtonBorder(),
                    shape = FinanceTheme.inputShape
                ) { Text("Crear $label") }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { periodToConfirmCreate = null },
                    shape = FinanceTheme.inputShape
                ) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun StatColumn(
    label: String,
    value: String,
    valueColor: Color,
    alignEnd: Boolean = false
) {
    Column(horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = FinanceTheme.colors.textMuted)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = valueColor)
    }
}

@Composable
private fun ComparisonRow(
    label: String,
    previousValue: String,
    deltaPercent: Float?,
    positiveIsGood: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = FinanceTheme.colors.textPrimary)
            Text("Anterior: $previousValue", style = MaterialTheme.typography.labelMedium, color = FinanceTheme.colors.textMuted)
        }
        val deltaText = deltaPercent?.let {
            val sign = if (it > 0f) "+" else ""
            "$sign${String.format(Locale.US, "%.1f%%", it)}"
        } ?: "N/A"
        val isGood = deltaPercent != null && ((positiveIsGood && deltaPercent >= 0f) || (!positiveIsGood && deltaPercent <= 0f))
        val color = when {
            deltaPercent == null -> FinanceTheme.colors.textMuted
            isGood -> FinanceTheme.colors.positive
            else -> FinanceTheme.colors.negative
        }
        Text(
            text = deltaText,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = color
        )
    }
}

private fun shareCsvFile(
    context: Context,
    workspaceName: String,
    rangeLabel: String,
    csvContent: String,
    onError: (String) -> Unit
) {
    runCatching {
        val safeName = workspaceName.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24)
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, "FinanceApp_${safeName}_$rangeLabel.csv")
        file.writeText(csvContent, Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Reporte financiero $workspaceName ($rangeLabel)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Exportar reporte CSV").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }.onFailure {
        onError("No se pudo exportar el CSV: ${it.message}")
    }
}
