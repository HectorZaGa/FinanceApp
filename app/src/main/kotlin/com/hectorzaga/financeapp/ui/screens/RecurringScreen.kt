// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hectorzaga.financeapp.domain.model.ApprovalStatus
import com.hectorzaga.financeapp.domain.model.Category
import com.hectorzaga.financeapp.domain.model.CurrencyCode
import com.hectorzaga.financeapp.domain.model.OccurrencePayment
import com.hectorzaga.financeapp.domain.model.OccurrenceStatus
import com.hectorzaga.financeapp.domain.model.PaymentMethod
import com.hectorzaga.financeapp.domain.model.RecurringFrequency
import com.hectorzaga.financeapp.domain.model.RecurringOccurrence
import com.hectorzaga.financeapp.domain.model.RecurringTemplate
import com.hectorzaga.financeapp.domain.model.TransactionType
import com.hectorzaga.financeapp.ui.FinanceAppUiState
import com.hectorzaga.financeapp.ui.RecurringTemplateFormDraft
import com.hectorzaga.financeapp.ui.components.ActiveMonthNavigator
import com.hectorzaga.financeapp.ui.components.CategoryIconHelper
import com.hectorzaga.financeapp.ui.components.FinanceCard
import com.hectorzaga.financeapp.ui.components.FinanceSegmentedTabs
import com.hectorzaga.financeapp.ui.components.MonthYearPickerDialog
import com.hectorzaga.financeapp.ui.components.SegmentedTabOption
import com.hectorzaga.financeapp.ui.components.SectionLabel
import com.hectorzaga.financeapp.ui.components.StatusPill
import com.hectorzaga.financeapp.ui.theme.FinanceTheme
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class RecurringViewMode(val label: String) {
    MONTHLY("Del mes"),
    TEMPLATES("Plantillas")
}

private val monthHeaderFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale("es", "PE"))
private val dueDateFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale("es", "PE"))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringScreen(
    uiState: FinanceAppUiState,
    onEnsureMonth: (year: Int, month: Int) -> Unit,
    onCreatePeriod: (YearMonth) -> Unit,
    onCreateTemplate: (
        type: TransactionType,
        name: String,
        description: String,
        expectedAmountCents: Long,
        categoryId: String,
        frequency: RecurringFrequency,
        customIntervalDays: Int?,
        startDateEpochDay: Long,
        endDateEpochDay: Long?,
        dueDayOfMonth: Int,
        secondDueDayOfMonth: Int?,
        lateFeeCents: Long,
        responsibleUserId: String?,
        notes: String,
        visibleMonth: YearMonth
    ) -> Unit,
    onUpdateTemplate: (
        templateId: String,
        name: String,
        description: String,
        expectedAmountCents: Long,
        categoryId: String,
        frequency: RecurringFrequency,
        customIntervalDays: Int?,
        endDateEpochDay: Long?,
        dueDayOfMonth: Int,
        secondDueDayOfMonth: Int?,
        lateFeeCents: Long,
        responsibleUserId: String?,
        isActive: Boolean,
        notes: String,
        applyToPendingFromEpochDay: Long?,
        visibleMonth: YearMonth
    ) -> Unit,
    onToggleTemplateActive: (templateId: String, isActive: Boolean, visibleMonth: YearMonth) -> Unit,
    onRecordPayment: (
        occurrenceId: String,
        amountCents: Long,
        lateFeeCents: Long,
        paidOnEpochDay: Long,
        paymentMethodId: String,
        isBilled: Boolean,
        notes: String
    ) -> Unit,
    onSetOccurrenceCancelled: (occurrenceId: String, cancelled: Boolean) -> Unit,
    onVoidPayment: (paymentId: String) -> Unit,
    createDraft: RecurringTemplateFormDraft? = null,
    onSaveCreateDraft: (RecurringTemplateFormDraft?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val activeWorkspace = uiState.activeWorkspace ?: return
    val activeMember = uiState.activeMember ?: return
    val currency = activeWorkspace.currency
    val isAdmin = activeMember.role.canManageWorkspace
    val canPay = activeMember.role.canCreateRecords
    val todayEpochDay = remember { LocalDate.now().toEpochDay() }

    var viewMode by remember { mutableStateOf(RecurringViewMode.MONTHLY) }
    var visibleMonth by remember { mutableStateOf(YearMonth.now()) }
    var showMonthPicker by remember { mutableStateOf(false) }
    var periodToConfirmCreate by remember { mutableStateOf<YearMonth?>(null) }

    val activeMonths = remember(uiState.workspacePeriods, uiState.transactions, uiState.recurringOccurrences) {
        val set = linkedSetOf<YearMonth>()
        uiState.workspacePeriods.forEach { set += YearMonth.of(it.year, it.month) }
        uiState.transactions.forEach { set += YearMonth.from(LocalDate.ofEpochDay(it.occurredOnEpochDay)) }
        uiState.recurringOccurrences.forEach { set += YearMonth.from(LocalDate.ofEpochDay(it.dueDateEpochDay)) }
        set.sorted()
    }
    val activeMonthsSet = remember(activeMonths) { activeMonths.toSet() }

    var showCreateTemplateSheet by remember { mutableStateOf(false) }
    var editingTemplate by remember { mutableStateOf<RecurringTemplate?>(null) }
    var payingOccurrence by remember { mutableStateOf<RecurringOccurrence?>(null) }
    var detailOccurrence by remember { mutableStateOf<RecurringOccurrence?>(null) }
    var paymentToVoid by remember { mutableStateOf<OccurrencePayment?>(null) }

    LaunchedEffect(activeWorkspace.id, visibleMonth, activeMonthsSet) {
        if (visibleMonth in activeMonthsSet) {
            onEnsureMonth(visibleMonth.year, visibleMonth.monthValue)
        }
    }

    val categoriesById = remember(uiState.categories) { uiState.categories.associateBy { it.id } }
    val methodsById = remember(uiState.paymentMethods) { uiState.paymentMethods.associateBy { it.id } }
    val templatesById = remember(uiState.recurringTemplates) { uiState.recurringTemplates.associateBy { it.id } }
    val paymentsByOccurrence = remember(uiState.occurrencePayments) {
        uiState.occurrencePayments.groupBy { it.occurrenceId }
    }

    val monthStartEpoch = visibleMonth.atDay(1).toEpochDay()
    val monthEndEpoch = visibleMonth.atEndOfMonth().toEpochDay()
    val monthOccurrences = remember(uiState.recurringOccurrences, monthStartEpoch, monthEndEpoch) {
        uiState.recurringOccurrences
            .filter { it.dueDateEpochDay in monthStartEpoch..monthEndEpoch }
            .sortedBy { it.dueDateEpochDay }
    }

    val activeMonthOccurrences = remember(monthOccurrences) {
        monthOccurrences.filter { it.status != OccurrenceStatus.CANCELLED }
    }
    val expectedMonthCents = remember(activeMonthOccurrences) {
        activeMonthOccurrences.sumOf { it.expectedAmountCents }
    }
    val paidMonthCents = remember(activeMonthOccurrences) {
        activeMonthOccurrences.sumOf { it.paidAmountCents }
    }
    val pendingMonthCents = remember(activeMonthOccurrences) {
        activeMonthOccurrences.sumOf { (it.expectedAmountCents - it.paidAmountCents).coerceAtLeast(0L) }
    }
    val overdueCount = remember(activeMonthOccurrences, todayEpochDay) {
        activeMonthOccurrences.count { it.isOverdue(todayEpochDay) }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Selector de modo: Del mes / Plantillas (control segmentado uniforme)
            item {
                FinanceSegmentedTabs(
                    options = listOf(
                        SegmentedTabOption("Del mes", monthOccurrences.size),
                        SegmentedTabOption("Plantillas", uiState.recurringTemplates.size)
                    ),
                    selectedIndex = viewMode.ordinal,
                    onSelect = { idx -> viewMode = RecurringViewMode.entries[idx] }
                )
            }

            if (viewMode == RecurringViewMode.MONTHLY) {
                // Navegador de mes
                item {
                    FinanceCard {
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
                                selectedMonth = visibleMonth,
                                activeMonths = activeMonths,
                                onSelectActiveMonth = { visibleMonth = it },
                                onOpenPicker = { showMonthPicker = true }
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            SummaryColumn(
                                label = "Esperado",
                                value = currency.formatCents(expectedMonthCents),
                                valueColor = FinanceTheme.colors.textPrimary
                            )
                            SummaryColumn(
                                label = "Pagado",
                                value = currency.formatCents(paidMonthCents),
                                valueColor = FinanceTheme.colors.positive
                            )
                            SummaryColumn(
                                label = "Pendiente",
                                value = currency.formatCents(pendingMonthCents),
                                valueColor = if (overdueCount > 0) FinanceTheme.colors.negative else FinanceTheme.colors.pending,
                                alignEnd = true
                            )
                        }

                        if (overdueCount > 0) {
                            Spacer(modifier = Modifier.height(10.dp))
                            StatusPill(
                                text = "$overdueCount obligación(es) vencida(s)",
                                textColor = FinanceTheme.colors.negative,
                                backgroundColor = FinanceTheme.colors.negativeSoft
                            )
                        }
                    }
                }

                if (monthOccurrences.isEmpty()) {
                    item {
                        FinanceCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Sin obligaciones para este mes",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = FinanceTheme.colors.textPrimary
                                )
                                Text(
                                    text = if (isAdmin) {
                                        "Crea una plantilla con el botón + para generar compromisos periódicos automáticamente."
                                    } else {
                                        "No hay gastos recurrentes programados en este período."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = FinanceTheme.colors.textMuted
                                )
                            }
                        }
                    }
                } else {
                    items(monthOccurrences, key = { it.id }) { occ ->
                        val cat = categoriesById[occ.categoryId]
                        val tpl = templatesById[occ.templateId]
                        val isIncome = tpl?.type == TransactionType.INCOME
                        val lateFeeCents = if (!isIncome) (tpl?.lateFeeCents ?: 0L) else 0L
                        val payments = paymentsByOccurrence[occ.id].orEmpty()
                        val pendingApprovalPayments = payments.count { it.approvalStatus == ApprovalStatus.PENDING_APPROVAL }

                        OccurrenceRowCard(
                            occurrence = occ,
                            isIncome = isIncome,
                            lateFeeCents = lateFeeCents,
                            currency = currency,
                            category = cat,
                            todayEpochDay = todayEpochDay,
                            pendingApprovalCount = pendingApprovalPayments,
                            canPay = canPay && occ.status != OccurrenceStatus.CANCELLED,
                            onClick = { detailOccurrence = occ },
                            onPayClick = { payingOccurrence = occ }
                        )
                    }
                }
            } else {
                // Vista Plantillas con seguimiento mensual (estilo captura de referencia)
                if (uiState.recurringTemplates.isEmpty()) {
                    item {
                        FinanceCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Sin plantillas recurrentes",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = FinanceTheme.colors.textPrimary
                                )
                                Text(
                                    text = "Agrega alquiler, internet, servicios o suscripciones para dar seguimiento mes a mes.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = FinanceTheme.colors.textMuted
                                )
                            }
                        }
                    }
                } else {
                    items(uiState.recurringTemplates, key = { it.id }) { tpl ->
                        val cat = categoriesById[tpl.categoryId]
                        val recentOccurrences = remember(uiState.recurringOccurrences, tpl.id) {
                            uiState.recurringOccurrences
                                .filter { it.templateId == tpl.id }
                                .sortedByDescending { it.dueDateEpochDay }
                                .take(3)
                        }
                        TemplateCard(
                            template = tpl,
                            currency = currency,
                            category = cat,
                            recentOccurrences = recentOccurrences,
                            todayEpochDay = todayEpochDay,
                            isAdmin = isAdmin,
                            onEdit = { editingTemplate = tpl },
                            onToggleActive = { active -> onToggleTemplateActive(tpl.id, active, visibleMonth) },
                            onClickOccurrence = { detailOccurrence = it }
                        )
                    }
                }
            }
        }

        if (isAdmin) {
            FloatingActionButton(
                onClick = { showCreateTemplateSheet = true },
                containerColor = FinanceTheme.colors.accent,
                contentColor = FinanceTheme.colors.onAccent,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Nuevo gasto recurrente"
                )
            }
        }
    }

    if (showCreateTemplateSheet) {
        RecurringTemplateFormSheet(
            currency = currency,
            categories = uiState.categories,
            members = uiState.members,
            initialDraft = createDraft,
            onSaveDraft = onSaveCreateDraft,
            onDismiss = { showCreateTemplateSheet = false },
            onSubmitCreate = { type, name, desc, amount, catId, freq, interval, start, end, dueDay, secondDay, lateFee, resp, notes ->
                onSaveCreateDraft(null)
                onCreateTemplate(
                    type, name, desc, amount, catId, freq, interval, start, end,
                    dueDay, secondDay, lateFee, resp, notes, visibleMonth
                )
                showCreateTemplateSheet = false
            },
            onSubmitUpdate = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> }
        )
    }

    editingTemplate?.let { tpl ->
        RecurringTemplateFormSheet(
            currency = currency,
            categories = uiState.categories,
            members = uiState.members,
            editingTemplate = tpl,
            onDismiss = { editingTemplate = null },
            onSubmitCreate = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
            onSubmitUpdate = { id, name, desc, amount, catId, freq, interval, end, dueDay, secondDay, lateFee, resp, active, notes, fromEpoch ->
                onUpdateTemplate(
                    id, name, desc, amount, catId, freq, interval, end,
                    dueDay, secondDay, lateFee, resp, active, notes, fromEpoch, visibleMonth
                )
                editingTemplate = null
            }
        )
    }

    payingOccurrence?.let { occ ->
        val tpl = templatesById[occ.templateId]
        val isIncome = tpl?.type == TransactionType.INCOME
        val defaultLateFee = if (!isIncome) (tpl?.lateFeeCents ?: 0L) else 0L
        RecordPaymentSheet(
            occurrence = occ,
            isIncome = isIncome,
            defaultLateFeeCents = defaultLateFee,
            currency = currency,
            paymentMethods = uiState.paymentMethods,
            actorRole = activeMember.role,
            onDismiss = { payingOccurrence = null },
            onConfirmPayment = { amountCents, lateFeeCents, paidOn, methodId, isBilled, notes ->
                onRecordPayment(occ.id, amountCents, lateFeeCents, paidOn, methodId, isBilled, notes)
                payingOccurrence = null
            }
        )
    }

    detailOccurrence?.let { occ ->
        val freshOcc = uiState.recurringOccurrences.firstOrNull { it.id == occ.id } ?: occ
        val payments = paymentsByOccurrence[freshOcc.id].orEmpty()
        val template = templatesById[freshOcc.templateId]
        OccurrenceDetailSheet(
            occurrence = freshOcc,
            templateName = template?.name ?: freshOcc.titleSnapshot,
            currency = currency,
            payments = payments,
            methodsById = methodsById,
            todayEpochDay = todayEpochDay,
            canPay = canPay && freshOcc.status != OccurrenceStatus.CANCELLED,
            isAdmin = isAdmin,
            onDismiss = { detailOccurrence = null },
            onRecordPayment = {
                detailOccurrence = null
                payingOccurrence = freshOcc
            },
            onToggleCancel = {
                onSetOccurrenceCancelled(freshOcc.id, freshOcc.status != OccurrenceStatus.CANCELLED)
                detailOccurrence = null
            },
            onVoidPayment = { payment ->
                paymentToVoid = payment
            }
        )
    }

    paymentToVoid?.let { targetPay ->
        AlertDialog(
            onDismissRequest = { paymentToVoid = null },
            containerColor = FinanceTheme.colors.surfaceCard,
            title = {
                Text(
                    text = "Anular pago registrado",
                    style = MaterialTheme.typography.titleLarge,
                    color = FinanceTheme.colors.textPrimary
                )
            },
            text = {
                Text(
                    text = "¿Seguro que deseas anular este pago de ${currency.formatCents(targetPay.amountCents)}? Se eliminará el gasto asociado y se recalculará el saldo de la obligación.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = FinanceTheme.colors.textMuted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onVoidPayment(targetPay.id)
                        paymentToVoid = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FinanceTheme.colors.negative,
                        contentColor = androidx.compose.ui.graphics.Color.White
                    ),
                    shape = FinanceTheme.inputShape
                ) { Text("Anular pago") }
            },
            dismissButton = {
                OutlinedButton(onClick = { paymentToVoid = null }, shape = FinanceTheme.inputShape) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showMonthPicker) {
        MonthYearPickerDialog(
            selectedMonth = visibleMonth,
            activeMonths = activeMonthsSet,
            onDismiss = { showMonthPicker = false },
            onSelectMonth = { picked ->
                showMonthPicker = false
                if (picked in activeMonthsSet) {
                    visibleMonth = picked
                } else {
                    periodToConfirmCreate = picked
                }
            }
        )
    }

    periodToConfirmCreate?.let { pendingYm ->
        val label = pendingYm.format(monthHeaderFormatter).replaceFirstChar { it.uppercase() }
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
                    text = "Aún no existe un período creado para $label. ¿Deseas crearlo para generar sus obligaciones recurrentes?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = FinanceTheme.colors.textMuted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreatePeriod(pendingYm)
                        visibleMonth = pendingYm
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
private fun OccurrenceRowCard(
    occurrence: RecurringOccurrence,
    isIncome: Boolean,
    lateFeeCents: Long,
    currency: CurrencyCode,
    category: Category?,
    todayEpochDay: Long,
    pendingApprovalCount: Int,
    canPay: Boolean,
    onClick: () -> Unit,
    onPayClick: () -> Unit
) {
    val catColor = category?.let { CategoryIconHelper.parseColor(it.colorHex) }
        ?: FinanceTheme.colors.accent
    val progress = if (occurrence.expectedAmountCents > 0L) {
        (occurrence.paidAmountCents.toFloat() / occurrence.expectedAmountCents.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val dueLabel = remember(occurrence.dueDateEpochDay) {
        LocalDate.ofEpochDay(occurrence.dueDateEpochDay).format(dueDateFormatter)
    }
    val overdue = occurrence.isOverdue(todayEpochDay)

    FinanceCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(catColor.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = CategoryIconHelper.iconFor(category?.iconKey ?: "category"),
                    contentDescription = null,
                    tint = catColor,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = occurrence.titleSnapshot,
                    style = MaterialTheme.typography.titleMedium,
                    color = FinanceTheme.colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${category?.name ?: "Categoría"} · ${if (isIncome) "Ingreso" else "Vence"} $dueLabel",
                    style = MaterialTheme.typography.labelMedium,
                    color = FinanceTheme.colors.textMuted
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = currency.formatCents(occurrence.expectedAmountCents),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isIncome) FinanceTheme.colors.positive else FinanceTheme.colors.textPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                OccurrenceStatusBadge(occurrence = occurrence, todayEpochDay = todayEpochDay)
            }
        }

        if (overdue && !isIncome && lateFeeCents > 0L) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Mora por atraso configurada: ${currency.formatCents(lateFeeCents)}",
                style = MaterialTheme.typography.labelMedium,
                color = FinanceTheme.colors.negative
            )
        }

        if (occurrence.paidAmountCents > 0L && occurrence.status != OccurrenceStatus.CANCELLED) {
            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { progress },
                color = if (occurrence.status == OccurrenceStatus.PAID) FinanceTheme.colors.positive else FinanceTheme.colors.pending,
                trackColor = FinanceTheme.colors.surfaceElevated,
                gapSize = 0.dp,
                drawStopIndicator = {},
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${if (isIncome) "Recibido" else "Pagado"}: ${currency.formatCents(occurrence.paidAmountCents)} de ${currency.formatCents(occurrence.expectedAmountCents)}",
                style = MaterialTheme.typography.labelMedium,
                color = FinanceTheme.colors.textMuted
            )
        }

        if (pendingApprovalCount > 0) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "$pendingApprovalCount registro(s) en espera de aprobación del Admin",
                style = MaterialTheme.typography.labelMedium,
                color = FinanceTheme.colors.pending
            )
        }

        if (canPay && occurrence.status != OccurrenceStatus.PAID) {
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onPayClick,
                colors = FinanceTheme.filledButtonColors(),
                border = FinanceTheme.filledButtonBorder(),
                shape = FinanceTheme.inputShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                val actionLabel = when {
                    isIncome && occurrence.status == OccurrenceStatus.PARTIAL -> "Completar ingreso"
                    isIncome -> "Confirmar ingreso"
                    occurrence.status == OccurrenceStatus.PARTIAL -> "Completar gasto"
                    else -> "Registrar gasto"
                }
                Text(actionLabel)
            }
        }
    }
}

@Composable
private fun TemplateCard(
    template: RecurringTemplate,
    currency: CurrencyCode,
    category: Category?,
    recentOccurrences: List<RecurringOccurrence>,
    todayEpochDay: Long,
    isAdmin: Boolean,
    onEdit: () -> Unit,
    onToggleActive: (Boolean) -> Unit,
    onClickOccurrence: (RecurringOccurrence) -> Unit
) {
    val catColor = category?.let { CategoryIconHelper.parseColor(it.colorHex) }
        ?: FinanceTheme.colors.accent

    FinanceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(catColor.copy(alpha = if (template.isActive) 0.20f else 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = CategoryIconHelper.iconFor(category?.iconKey ?: "category"),
                    contentDescription = null,
                    tint = if (template.isActive) catColor else FinanceTheme.colors.textMuted,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = template.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (template.isActive) FinanceTheme.colors.textPrimary else FinanceTheme.colors.textMuted
                )
                val daysText = if (template.frequency == RecurringFrequency.BIWEEKLY && template.secondDueDayOfMonth != null) {
                    "Días ${template.dueDayOfMonth} y ${template.secondDueDayOfMonth}"
                } else {
                    "Día ${template.dueDayOfMonth}"
                }
                val lateFeeTag = if (template.type == TransactionType.EXPENSE && template.lateFeeCents > 0L) {
                    " · Mora ${currency.formatCents(template.lateFeeCents)}"
                } else ""
                Text(
                    text = "${currency.formatCents(template.expectedAmountCents)} · ${template.frequency.label} · $daysText$lateFeeTag",
                    style = MaterialTheme.typography.labelMedium,
                    color = FinanceTheme.colors.textMuted
                )
            }

            if (isAdmin) {
                IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Editar plantilla",
                        tint = FinanceTheme.colors.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Switch(
                    checked = template.isActive,
                    onCheckedChange = onToggleActive
                )
            }
        }

        if (recentOccurrences.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = FinanceTheme.colors.outlineGhost)
            Spacer(modifier = Modifier.height(10.dp))
            SectionLabel(text = "SEGUIMIENTO MENSUAL")
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                recentOccurrences.forEach { occ ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onClickOccurrence(occ) }
                            .padding(vertical = 4.dp, horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = occ.periodKey,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = FinanceTheme.colors.textPrimary
                            )
                            Text(
                                text = currency.formatCents(occ.expectedAmountCents),
                                style = MaterialTheme.typography.labelMedium,
                                color = FinanceTheme.colors.textMuted
                            )
                        }
                        OccurrenceStatusBadge(occurrence = occ, todayEpochDay = todayEpochDay)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OccurrenceDetailSheet(
    occurrence: RecurringOccurrence,
    templateName: String,
    currency: CurrencyCode,
    payments: List<OccurrencePayment>,
    methodsById: Map<String, PaymentMethod>,
    todayEpochDay: Long,
    canPay: Boolean,
    isAdmin: Boolean,
    onDismiss: () -> Unit,
    onRecordPayment: () -> Unit,
    onToggleCancel: () -> Unit,
    onVoidPayment: (OccurrencePayment) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = FinanceTheme.colors.surfaceCard,
        tonalElevation = 0.dp,
        modifier = Modifier.statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = templateName,
                        style = MaterialTheme.typography.titleLarge,
                        color = FinanceTheme.colors.textPrimary
                    )
                    Text(
                        text = "Período ${occurrence.periodKey} · Vence ${LocalDate.ofEpochDay(occurrence.dueDateEpochDay).format(dueDateFormatter)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = FinanceTheme.colors.textMuted
                    )
                }
                OccurrenceStatusBadge(occurrence = occurrence, todayEpochDay = todayEpochDay)
            }

            HorizontalDivider(color = FinanceTheme.colors.outlineGhost)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SummaryColumn("Esperado", currency.formatCents(occurrence.expectedAmountCents), FinanceTheme.colors.textPrimary)
                SummaryColumn("Pagado", currency.formatCents(occurrence.paidAmountCents), FinanceTheme.colors.positive, alignEnd = true)
            }

            if (payments.isNotEmpty()) {
                SectionLabel(text = "PAGOS REGISTRADOS (${payments.size})")
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    payments.forEach { pay ->
                        val pmName = methodsById[pay.paymentMethodId]?.name ?: "Método"
                        val payDate = LocalDate.ofEpochDay(pay.paidOnEpochDay).format(dueDateFormatter)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(FinanceTheme.colors.surfaceElevated)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = currency.formatCents(pay.amountCents),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = FinanceTheme.colors.textPrimary
                                )
                                Text(
                                    text = "$payDate · $pmName",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = FinanceTheme.colors.textMuted
                                )
                                if (pay.approvalStatus != ApprovalStatus.APPROVED) {
                                    Text(
                                        text = if (pay.approvalStatus == ApprovalStatus.PENDING_APPROVAL) "Pendiente de aprobación" else "Rechazado",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (pay.approvalStatus == ApprovalStatus.PENDING_APPROVAL) FinanceTheme.colors.pending else FinanceTheme.colors.negative
                                    )
                                }
                            }
                            if (isAdmin) {
                                IconButton(
                                    onClick = { onVoidPayment(pay) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Anular pago",
                                        tint = FinanceTheme.colors.negative,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isAdmin) {
                    OutlinedButton(
                        onClick = onToggleCancel,
                        shape = FinanceTheme.inputShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (occurrence.status == OccurrenceStatus.CANCELLED) Icons.Rounded.Replay else Icons.Rounded.Block,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (occurrence.status == OccurrenceStatus.CANCELLED) "Reabrir" else "Cancelar")
                    }
                }
                if (canPay) {
                    Button(
                        onClick = onRecordPayment,
                        colors = FinanceTheme.filledButtonColors(),
                        shape = FinanceTheme.inputShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Registrar pago")
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun OccurrenceStatusBadge(
    occurrence: RecurringOccurrence,
    todayEpochDay: Long
) {
    when {
        occurrence.status == OccurrenceStatus.PAID -> StatusPill(
            text = "Pagado",
            textColor = FinanceTheme.colors.positive,
            backgroundColor = FinanceTheme.colors.positiveSoft
        )
        occurrence.status == OccurrenceStatus.CANCELLED -> StatusPill(
            text = "Cancelado",
            textColor = FinanceTheme.colors.textMuted,
            backgroundColor = FinanceTheme.colors.surfaceElevated
        )
        occurrence.isOverdue(todayEpochDay) -> StatusPill(
            text = if (occurrence.status == OccurrenceStatus.PARTIAL) "Vencido (Parcial)" else "Vencido",
            textColor = FinanceTheme.colors.negative,
            backgroundColor = FinanceTheme.colors.negativeSoft
        )
        occurrence.status == OccurrenceStatus.PARTIAL -> StatusPill(
            text = "Parcial",
            textColor = FinanceTheme.colors.pending,
            backgroundColor = FinanceTheme.colors.pendingSoft
        )
        else -> StatusPill(
            text = "Pendiente",
            textColor = FinanceTheme.colors.pending,
            backgroundColor = FinanceTheme.colors.pendingSoft
        )
    }
}

@Composable
private fun SummaryColumn(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    alignEnd: Boolean = false
) {
    Column(horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = FinanceTheme.colors.textMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = valueColor
        )
    }
}
