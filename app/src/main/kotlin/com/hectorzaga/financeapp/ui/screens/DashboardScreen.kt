package com.hectorzaga.financeapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hectorzaga.financeapp.domain.model.TransactionType
import com.hectorzaga.financeapp.domain.rules.FinanceAnalytics
import com.hectorzaga.financeapp.ui.FinanceAppUiState
import com.hectorzaga.financeapp.ui.components.ActiveMonthNavigator
import com.hectorzaga.financeapp.ui.components.CategoryIconHelper
import com.hectorzaga.financeapp.ui.components.FinanceCard
import com.hectorzaga.financeapp.ui.components.MonthYearPickerDialog
import com.hectorzaga.financeapp.ui.components.SectionLabel
import com.hectorzaga.financeapp.ui.components.StatusPill
import com.hectorzaga.financeapp.ui.theme.FinanceTheme
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dashMonthFmt = DateTimeFormatter.ofPattern("MMMM yyyy", Locale("es", "PE"))
private val dashShortMonthFmt = DateTimeFormatter.ofPattern("MMM", Locale("es", "PE"))
private val dashDayFmt = DateTimeFormatter.ofPattern("dd MMM", Locale("es", "PE"))

@Composable
fun DashboardScreen(
    uiState: FinanceAppUiState,
    onEnsureMonth: (year: Int, month: Int) -> Unit,
    onCreatePeriod: (YearMonth) -> Unit,
    onOpenMovements: (MovementFilterTab) -> Unit,
    onOpenRecurring: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeWorkspace = uiState.activeWorkspace ?: return
    val currency = activeWorkspace.currency
    val todayEpochDay = remember { LocalDate.now().toEpochDay() }
    val currentCalendarMonth = remember { YearMonth.now() }

    val activeMonths = remember(uiState.workspacePeriods, uiState.transactions, uiState.recurringOccurrences) {
        val set = linkedSetOf<YearMonth>()
        uiState.workspacePeriods.forEach { set += YearMonth.of(it.year, it.month) }
        uiState.transactions.forEach { set += YearMonth.from(LocalDate.ofEpochDay(it.occurredOnEpochDay)) }
        uiState.recurringOccurrences.forEach { set += YearMonth.from(LocalDate.ofEpochDay(it.dueDateEpochDay)) }
        set.sorted()
    }
    val activeMonthsSet = remember(activeMonths) { activeMonths.toSet() }

    var selectedMonth by remember { mutableStateOf(currentCalendarMonth) }
    var filterAuthorId by remember { mutableStateOf<String?>(null) }
    var filterCategoryId by remember { mutableStateOf<String?>(null) }
    var showMonthPicker by remember { mutableStateOf(false) }
    var periodToConfirmCreate by remember { mutableStateOf<YearMonth?>(null) }

    LaunchedEffect(activeWorkspace.id, selectedMonth, activeMonthsSet) {
        if (selectedMonth in activeMonthsSet) {
            onEnsureMonth(selectedMonth.year, selectedMonth.monthValue)
        }
    }

    val summary = remember(
        selectedMonth,
        uiState.transactions,
        uiState.recurringOccurrences,
        uiState.recurringTemplates,
        uiState.categories,
        todayEpochDay,
        filterAuthorId,
        filterCategoryId
    ) {
        FinanceAnalytics.computeDashboardSummary(
            month = selectedMonth,
            transactions = uiState.transactions,
            occurrences = uiState.recurringOccurrences,
            categories = uiState.categories,
            todayEpochDay = todayEpochDay,
            templates = uiState.recurringTemplates,
            filterAuthorId = filterAuthorId,
            filterCategoryId = filterCategoryId
        )
    }

    val categoriesById = remember(uiState.categories) { uiState.categories.associateBy { it.id } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Banner de pendientes de aprobación
        if (uiState.pendingApprovalsCount > 0) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(FinanceTheme.colors.pendingSoft)
                        .clickable { onOpenMovements(MovementFilterTab.PENDING) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.HourglassTop,
                        contentDescription = null,
                        tint = FinanceTheme.colors.pending,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${uiState.pendingApprovalsCount} movimiento(s) por aprobar",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = FinanceTheme.colors.pending
                        )
                        Text(
                            text = "No se incluyen en los indicadores hasta ser aprobados.",
                            style = MaterialTheme.typography.labelMedium,
                            color = FinanceTheme.colors.textMuted
                        )
                    }
                }
            }
        }

        // Navegador de mes + filtros dinámicos
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Resumen financiero",
                        style = MaterialTheme.typography.titleLarge,
                        color = FinanceTheme.colors.textPrimary
                    )
                    ActiveMonthNavigator(
                        selectedMonth = selectedMonth,
                        activeMonths = activeMonths,
                        onSelectActiveMonth = { selectedMonth = it },
                        onOpenPicker = { showMonthPicker = true }
                    )
                }

                // Tarjeta de bienvenida para iniciar el primer período mensual
                if (activeMonths.isEmpty()) {
                    val monthName = currentCalendarMonth.format(dashMonthFmt)
                        .replaceFirstChar { it.uppercase() }
                    FinanceCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(FinanceTheme.colors.accentSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = null,
                                    tint = FinanceTheme.colors.accentContent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Iniciar $monthName",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = FinanceTheme.colors.textPrimary
                                )
                                Text(
                                    text = "Crea tu primer período mensual para empezar a registrar movimientos. Los meses siguientes se crearán automáticamente.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = FinanceTheme.colors.textMuted
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                onCreatePeriod(currentCalendarMonth)
                                selectedMonth = currentCalendarMonth
                            },
                            colors = FinanceTheme.filledButtonColors(),
                            border = FinanceTheme.filledButtonBorder(),
                            shape = FinanceTheme.inputShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Crear período de $monthName")
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DashboardCategoryFilter(
                        categories = uiState.categories,
                        selectedId = filterCategoryId,
                        onSelect = { filterCategoryId = it }
                    )
                    if (uiState.members.size > 1) {
                        DashboardAuthorFilter(
                            members = uiState.members,
                            selectedId = filterAuthorId,
                            onSelect = { filterAuthorId = it }
                        )
                    }
                    if (filterAuthorId != null || filterCategoryId != null) {
                        FilterChip(
                            selected = false,
                            onClick = {
                                filterAuthorId = null
                                filterCategoryId = null
                            },
                            label = { Text("Limpiar filtros") }
                        )
                    }
                }
            }
        }

        // Grid 2x2 de KPIs principales (orden: Balance neto, Pendientes arriba; Ingresos, Gastos abajo)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        label = "Balance neto",
                        value = currency.formatCents(summary.netBalanceCents),
                        valueColor = if (summary.netBalanceCents < 0L) FinanceTheme.colors.negative else FinanceTheme.colors.textPrimary,
                        onClick = { onOpenMovements(MovementFilterTab.ALL) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    KpiCard(
                        label = "Gastos pendientes",
                        value = currency.formatCents(summary.pendingRecurringCents),
                        valueColor = FinanceTheme.colors.pending,
                        subtitle = if (summary.estimatedLateFeesCents > 0L) {
                            "Mora est.: ${currency.formatCents(summary.estimatedLateFeesCents)}"
                        } else null,
                        onClick = { onOpenMovements(MovementFilterTab.PENDING) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        label = "Ingresos del mes",
                        value = currency.formatCents(summary.incomeCents),
                        valueColor = FinanceTheme.colors.positive,
                        subtitle = if (summary.pendingRecurringIncomeCents > 0L) {
                            "Fijo por confirmar: ${currency.formatCents(summary.pendingRecurringIncomeCents)}"
                        } else null,
                        onClick = { onOpenMovements(MovementFilterTab.INCOME) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    KpiCard(
                        label = "Gastos del mes",
                        value = currency.formatCents(summary.committedExpenseCents),
                        valueColor = FinanceTheme.colors.negative,
                        subtitle = if (summary.pendingRecurringCents > 0L) {
                            "Pagados: ${currency.formatCents(summary.paidExpenseCents)}"
                        } else null,
                        onClick = { onOpenMovements(MovementFilterTab.EXPENSE) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }

                // Indicadores complementarios: Vencidos + Total recurrentes del mes
                FinanceCard(onClick = onOpenRecurring) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Obligaciones recurrentes del mes",
                                style = MaterialTheme.typography.labelMedium,
                                color = FinanceTheme.colors.textMuted
                            )
                            Text(
                                text = currency.formatCents(summary.totalRecurringExpectedCents),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = FinanceTheme.colors.textPrimary
                            )
                        }
                        if (summary.overdueCount > 0) {
                            StatusPill(
                                text = "Vencidos: ${currency.formatCents(summary.overdueRecurringCents)}",
                                textColor = FinanceTheme.colors.negative,
                                backgroundColor = FinanceTheme.colors.negativeSoft
                            )
                        } else {
                            StatusPill(
                                text = "Sin vencidos",
                                textColor = FinanceTheme.colors.positive,
                                backgroundColor = FinanceTheme.colors.positiveSoft
                            )
                        }
                    }
                }
            }
        }

        // Evolución financiera (últimos 6 meses) — barras horizontales estilo referencia
        item {
            FinanceCard {
                SectionLabel(text = "EVOLUCIÓN FINANCIERA (6 MESES)")
                Spacer(modifier = Modifier.height(10.dp))
                val maxVal = summary.monthlyEvolution
                    .flatMap { listOf(it.incomeCents, it.expenseCents) }
                    .maxOrNull()
                    ?.coerceAtLeast(1L) ?: 1L

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    summary.monthlyEvolution.forEach { point ->
                        val monthLabel = point.yearMonth.format(dashShortMonthFmt)
                            .replaceFirstChar { it.uppercase() }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = monthLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = FinanceTheme.colors.textPrimary
                                )
                                Text(
                                    text = "Bal: ${currency.formatCents(point.netBalanceCents)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = FinanceTheme.colors.textMuted
                                )
                            }
                            HorizontalMetricBar(
                                label = "Ingresos",
                                valueLabel = FinanceAnalytics.formatCompactAmount(point.incomeCents),
                                fraction = (point.incomeCents.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f),
                                barColor = FinanceTheme.colors.accent
                            )
                            HorizontalMetricBar(
                                label = "Gastos",
                                valueLabel = FinanceAnalytics.formatCompactAmount(point.expenseCents),
                                fraction = (point.expenseCents.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f),
                                barColor = FinanceTheme.colors.positive
                            )
                        }
                    }
                }
            }
        }

        // Distribución de gastos por categorías
        item {
            FinanceCard {
                SectionLabel(text = "GASTOS POR CATEGORÍA")
                Spacer(modifier = Modifier.height(10.dp))
                if (summary.expenseByCategory.isEmpty()) {
                    Text(
                        text = "Aún no hay gastos aprobados en este mes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FinanceTheme.colors.textMuted
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        summary.expenseByCategory.take(6).forEach { item ->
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
                                        text = "${currency.formatCents(item.amountCents)} (${String.format(Locale.US, "%.0f%%", item.sharePercent)})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = FinanceTheme.colors.textPrimary
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { (item.sharePercent / 100f).coerceIn(0f, 1f) },
                                    color = catColor,
                                    trackColor = FinanceTheme.colors.surfaceElevated,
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

        // Próximos vencimientos
        item {
            FinanceCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionLabel(text = "PRÓXIMOS VENCIMIENTOS")
                    TextButton(onClick = onOpenRecurring) { Text("Ver fijos") }
                }
                if (summary.upcomingOccurrences.isEmpty()) {
                    Text(
                        text = "No tienes pagos recurrentes pendientes en este mes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FinanceTheme.colors.textMuted
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        summary.upcomingOccurrences.forEach { occ ->
                            val overdue = occ.isOverdue(todayEpochDay)
                            val remaining = (occ.expectedAmountCents - occ.paidAmountCents).coerceAtLeast(0L)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = occ.titleSnapshot,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = FinanceTheme.colors.textPrimary
                                    )
                                    Text(
                                        text = "Vence ${LocalDate.ofEpochDay(occ.dueDateEpochDay).format(dashDayFmt)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (overdue) FinanceTheme.colors.negative else FinanceTheme.colors.textMuted
                                    )
                                }
                                Text(
                                    text = currency.formatCents(remaining),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (overdue) FinanceTheme.colors.negative else FinanceTheme.colors.pending
                                )
                            }
                        }
                    }
                }
            }
        }

        // Últimos movimientos
        item {
            FinanceCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionLabel(text = "ÚLTIMOS MOVIMIENTOS")
                    TextButton(onClick = { onOpenMovements(MovementFilterTab.ALL) }) { Text("Ver todos") }
                }
                if (summary.recentTransactions.isEmpty()) {
                    Text(
                        text = "Sin movimientos aprobados en este mes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FinanceTheme.colors.textMuted
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        summary.recentTransactions.forEach { tx ->
                            val cat = categoriesById[tx.categoryId]
                            val signed = if (tx.type == TransactionType.INCOME) tx.amountCents else -tx.amountCents
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tx.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = FinanceTheme.colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${cat?.name ?: "Categoría"} · ${LocalDate.ofEpochDay(tx.occurredOnEpochDay).format(dashDayFmt)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = FinanceTheme.colors.textMuted
                                    )
                                }
                                Text(
                                    text = currency.formatCents(signed, showSign = true),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (tx.type == TransactionType.INCOME) FinanceTheme.colors.positive else FinanceTheme.colors.negative
                                )
                            }
                        }
                    }
                }
            }
        }

        // Actividad reciente
        if (uiState.activityLogs.isNotEmpty()) {
            item {
                FinanceCard {
                    SectionLabel(text = "ACTIVIDAD RECIENTE")
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        uiState.activityLogs.take(5).forEachIndexed { idx, log ->
                            if (idx > 0) HorizontalDivider(color = FinanceTheme.colors.outlineGhost)
                            Column {
                                Text(
                                    text = log.summary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = FinanceTheme.colors.textPrimary
                                )
                                Text(
                                    text = log.actorName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = FinanceTheme.colors.textMuted
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }

    if (showMonthPicker) {
        MonthYearPickerDialog(
            selectedMonth = selectedMonth,
            activeMonths = activeMonthsSet,
            onDismiss = { showMonthPicker = false },
            onSelectMonth = { picked ->
                showMonthPicker = false
                if (picked in activeMonthsSet) {
                    selectedMonth = picked
                } else {
                    periodToConfirmCreate = picked
                }
            }
        )
    }

    periodToConfirmCreate?.let { pendingYm ->
        val label = pendingYm.format(dashMonthFmt).replaceFirstChar { it.uppercase() }
        AlertDialog(
            onDismissRequest = { periodToConfirmCreate = null },
            containerColor = FinanceTheme.colors.surfaceCard,
            title = {
                Text(
                    text = "Crear período de $label",
                    style = MaterialTheme.typography.titleLarge,
                    color = FinanceTheme.colors.textPrimary
                )
            },
            text = {
                Text(
                    text = "Todavía no existe un registro para $label en este espacio. ¿Deseas crearlo para trabajar con sus movimientos y gastos fijos?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = FinanceTheme.colors.textMuted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreatePeriod(pendingYm)
                        selectedMonth = pendingYm
                        periodToConfirmCreate = null
                    },
                    colors = FinanceTheme.filledButtonColors(),
                    shape = FinanceTheme.inputShape
                ) { Text("Crear período") }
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
private fun KpiCard(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null
) {
    FinanceCard(
        modifier = modifier.heightIn(min = 96.dp),
        onClick = onClick
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = FinanceTheme.colors.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = FinanceTheme.colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HorizontalMetricBar(
    label: String,
    valueLabel: String,
    fraction: Float,
    barColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = FinanceTheme.colors.textMuted
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium,
                color = FinanceTheme.colors.textPrimary
            )
        }
        LinearProgressIndicator(
            progress = { fraction },
            color = barColor,
            trackColor = FinanceTheme.colors.surfaceElevated,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
        )
    }
}

@Composable
private fun DashboardCategoryFilter(
    categories: List<com.hectorzaga.financeapp.domain.model.Category>,
    selectedId: String?,
    onSelect: (String?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedName = categories.firstOrNull { it.id == selectedId }?.name
    Box {
        FilterChip(
            selected = selectedId != null,
            onClick = { expanded = true },
            leadingIcon = { Icon(Icons.Rounded.FilterList, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text(selectedName ?: "Categoría") }
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("Todas") }, onClick = { expanded = false; onSelect(null) })
            categories.forEach { cat ->
                DropdownMenuItem(text = { Text(cat.name) }, onClick = { expanded = false; onSelect(cat.id) })
            }
        }
    }
}

@Composable
private fun DashboardAuthorFilter(
    members: List<com.hectorzaga.financeapp.domain.model.WorkspaceMember>,
    selectedId: String?,
    onSelect: (String?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedName = members.firstOrNull { it.userId == selectedId }?.displayName
    Box {
        FilterChip(
            selected = selectedId != null,
            onClick = { expanded = true },
            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text(selectedName ?: "Usuario") }
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("Todos") }, onClick = { expanded = false; onSelect(null) })
            members.forEach { m ->
                DropdownMenuItem(text = { Text(m.displayName) }, onClick = { expanded = false; onSelect(m.userId) })
            }
        }
    }
}
