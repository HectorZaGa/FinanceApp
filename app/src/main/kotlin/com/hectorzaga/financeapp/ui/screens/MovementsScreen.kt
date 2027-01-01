// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hectorzaga.financeapp.domain.model.ApprovalStatus
import com.hectorzaga.financeapp.domain.model.Category
import com.hectorzaga.financeapp.domain.model.CurrencyCode
import com.hectorzaga.financeapp.domain.model.OccurrenceStatus
import com.hectorzaga.financeapp.domain.model.PaymentMethod
import com.hectorzaga.financeapp.domain.model.RecurringOccurrence
import com.hectorzaga.financeapp.domain.model.Transaction
import com.hectorzaga.financeapp.domain.model.TransactionType
import com.hectorzaga.financeapp.domain.model.WorkspaceRole
import com.hectorzaga.financeapp.domain.rules.FinanceRules
import com.hectorzaga.financeapp.ui.FinanceAppUiState
import com.hectorzaga.financeapp.ui.TransactionFormDraft
import com.hectorzaga.financeapp.ui.components.CategoryFilterDropdown
import com.hectorzaga.financeapp.ui.components.CategoryIconHelper
import com.hectorzaga.financeapp.ui.components.FinanceCard
import com.hectorzaga.financeapp.ui.components.FinanceDropdownMenu
import com.hectorzaga.financeapp.ui.components.FinanceFilterButton
import com.hectorzaga.financeapp.ui.components.MemberFilterDropdown
import com.hectorzaga.financeapp.ui.components.StatusPill
import com.hectorzaga.financeapp.ui.theme.FinanceTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class MovementFilterTab(val label: String) {
    ALL("Todos"),
    INCOME("Ingresos"),
    EXPENSE("Gastos"),
    PENDING("Pendientes")
}

private enum class MovementSortOrder(val label: String) {
    DATE_DESC("Fecha ↓"),
    DATE_ASC("Fecha ↑"),
    AMOUNT_DESC("Importe ↓"),
    AMOUNT_ASC("Importe ↑")
}

private val movementDateFmt = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale("es", "PE"))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovementsScreen(
    uiState: FinanceAppUiState,
    onCreateTransaction: (
        type: TransactionType,
        description: String,
        amountCents: Long,
        occurredOnEpochDay: Long,
        categoryId: String,
        paymentMethodId: String,
        isBilled: Boolean,
        notes: String
    ) -> Unit,
    onUpdateTransaction: (
        transactionId: String,
        type: TransactionType,
        description: String,
        amountCents: Long,
        occurredOnEpochDay: Long,
        categoryId: String,
        paymentMethodId: String,
        isBilled: Boolean,
        notes: String
    ) -> Unit,
    onDeleteTransaction: (String) -> Unit,
    onReviewTransaction: (transactionId: String, approve: Boolean, reason: String?) -> Unit,
    onRecordOccurrencePayment: (
        occurrenceId: String,
        amountCents: Long,
        lateFeeCents: Long,
        paidOnEpochDay: Long,
        paymentMethodId: String,
        isBilled: Boolean,
        notes: String
    ) -> Unit,
    requestedFilter: Pair<MovementFilterTab, Int>? = null,
    createDraft: TransactionFormDraft? = null,
    onSaveCreateDraft: (TransactionFormDraft?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val activeWorkspace = uiState.activeWorkspace ?: return
    val activeMember = uiState.activeMember ?: return
    val currency = activeWorkspace.currency
    val todayEpochDay = remember { LocalDate.now().toEpochDay() }

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(MovementFilterTab.ALL) }
    var selectedCategoryFilterId by remember { mutableStateOf<String?>(null) }
    var selectedAuthorFilterId by remember { mutableStateOf<String?>(null) }
    var sortOrder by remember { mutableStateOf(MovementSortOrder.DATE_DESC) }

    LaunchedEffect(requestedFilter) {
        requestedFilter?.let { (tab, _) ->
            selectedFilter = tab
        }
    }

    var showCreateSheet by remember { mutableStateOf(false) }
    var editingTransaction by remember { mutableStateOf<Transaction?>(null) }
    var detailTransaction by remember { mutableStateOf<Transaction?>(null) }
    var rejectingTransaction by remember { mutableStateOf<Transaction?>(null) }
    var deletingTransaction by remember { mutableStateOf<Transaction?>(null) }
    var payingOccurrence by remember { mutableStateOf<RecurringOccurrence?>(null) }

    val categoriesById = remember(uiState.categories) { uiState.categories.associateBy { it.id } }
    val methodsById = remember(uiState.paymentMethods) { uiState.paymentMethods.associateBy { it.id } }
    val templatesById = remember(uiState.recurringTemplates) { uiState.recurringTemplates.associateBy { it.id } }
    val membersById = remember(uiState.members) { uiState.members.associateBy { it.userId } }

    val openOccurrences = remember(uiState.recurringOccurrences) {
        uiState.recurringOccurrences.filter { occ ->
            (occ.status == OccurrenceStatus.PENDING || occ.status == OccurrenceStatus.PARTIAL) &&
                (occ.expectedAmountCents - occ.paidAmountCents) > 0L
        }
    }

    val filteredPendingOccurrences = remember(
        openOccurrences,
        templatesById,
        categoriesById,
        membersById,
        searchQuery,
        selectedFilter,
        selectedCategoryFilterId,
        selectedAuthorFilterId,
        sortOrder
    ) {
        val tokens = searchQuery.trim().lowercase(Locale.getDefault())
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
        openOccurrences.filter { occ ->
            val tpl = templatesById[occ.templateId]
            val isIncome = tpl?.type == TransactionType.INCOME
            val matchesTab = when (selectedFilter) {
                MovementFilterTab.ALL -> true
                MovementFilterTab.INCOME -> isIncome
                MovementFilterTab.EXPENSE -> !isIncome
                MovementFilterTab.PENDING -> true
            }
            val matchesSearch = if (tokens.isEmpty()) {
                true
            } else {
                val dueDate = LocalDate.ofEpochDay(occ.dueDateEpochDay)
                val remaining = (occ.expectedAmountCents - occ.paidAmountCents).coerceAtLeast(0L)
                val catName = categoriesById[occ.categoryId]?.name.orEmpty()
                val respName = occ.responsibleUserId?.let { membersById[it]?.displayName }.orEmpty()
                val overdueWord = if (occ.isOverdue(todayEpochDay) && !isIncome) "vencido mora atrasado" else ""
                val statusWord = if (occ.status == OccurrenceStatus.PARTIAL) "parcial pendiente" else "pendiente"
                val typeWord = if (isIncome) "ingreso fijo recurrente" else "gasto fijo recurrente servicio vence"
                val amountStr = String.format(Locale.US, "%.2f %d", remaining / 100.0, remaining / 100L)
                val searchable = listOf(
                    occ.titleSnapshot,
                    occ.periodKey,
                    catName,
                    tpl?.description.orEmpty(),
                    tpl?.notes.orEmpty(),
                    respName,
                    dueDate.format(movementDateFmt),
                    dueDate.toString(),
                    dueDate.dayOfMonth.toString(),
                    typeWord,
                    statusWord,
                    overdueWord,
                    amountStr
                ).joinToString(" ").lowercase(Locale.getDefault())
                tokens.all { token -> searchable.contains(token) }
            }
            val matchesCategory = selectedCategoryFilterId == null || occ.categoryId == selectedCategoryFilterId
            val matchesAuthor = selectedAuthorFilterId == null || occ.responsibleUserId == selectedAuthorFilterId
            matchesTab && matchesSearch && matchesCategory && matchesAuthor
        }.let { list ->
            when (sortOrder) {
                MovementSortOrder.DATE_DESC -> list.sortedByDescending { it.dueDateEpochDay }
                MovementSortOrder.DATE_ASC -> list.sortedBy { it.dueDateEpochDay }
                MovementSortOrder.AMOUNT_DESC -> list.sortedByDescending { it.expectedAmountCents - it.paidAmountCents }
                MovementSortOrder.AMOUNT_ASC -> list.sortedBy { it.expectedAmountCents - it.paidAmountCents }
            }
        }
    }

    val pendingOccurrencesRemainingCents = remember(filteredPendingOccurrences) {
        filteredPendingOccurrences.sumOf { (it.expectedAmountCents - it.paidAmountCents).coerceAtLeast(0L) }
    }
    val totalPendingChipCount = uiState.pendingApprovalsCount + openOccurrences.size

    val filteredTransactions = remember(
        uiState.transactions,
        categoriesById,
        methodsById,
        searchQuery,
        selectedFilter,
        selectedCategoryFilterId,
        selectedAuthorFilterId,
        sortOrder
    ) {
        val tokens = searchQuery.trim().lowercase(Locale.getDefault())
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
        uiState.transactions.filter { tx ->
            val matchesTab = when (selectedFilter) {
                MovementFilterTab.ALL -> true
                MovementFilterTab.INCOME -> tx.type == TransactionType.INCOME
                MovementFilterTab.EXPENSE -> tx.type == TransactionType.EXPENSE
                MovementFilterTab.PENDING -> tx.approvalStatus != ApprovalStatus.APPROVED
            }
            val matchesSearch = if (tokens.isEmpty()) {
                true
            } else {
                val txDate = LocalDate.ofEpochDay(tx.occurredOnEpochDay)
                val catName = categoriesById[tx.categoryId]?.name.orEmpty()
                val methodName = methodsById[tx.paymentMethodId]?.name.orEmpty()
                val typeWord = if (tx.type == TransactionType.INCOME) "ingreso" else "gasto"
                val fixedWord = if (tx.recurringOccurrenceId != null) "fijo recurrente" else ""
                val billedWord = if (tx.type == TransactionType.EXPENSE) {
                    if (tx.isBilled) "facturado factura comprobante" else "no facturado"
                } else ""
                val statusWord = when (tx.approvalStatus) {
                    ApprovalStatus.APPROVED -> "aprobado"
                    ApprovalStatus.PENDING_APPROVAL -> "pendiente aprobacion"
                    ApprovalStatus.REJECTED -> "rechazado"
                }
                val amountStr = String.format(Locale.US, "%.2f %d", tx.amountCents / 100.0, tx.amountCents / 100L)
                val searchable = listOf(
                    tx.description,
                    tx.notes,
                    catName,
                    methodName,
                    tx.createdByName,
                    txDate.format(movementDateFmt),
                    txDate.toString(),
                    typeWord,
                    fixedWord,
                    billedWord,
                    statusWord,
                    amountStr
                ).joinToString(" ").lowercase(Locale.getDefault())
                tokens.all { token -> searchable.contains(token) }
            }
            val matchesCategory = selectedCategoryFilterId == null || tx.categoryId == selectedCategoryFilterId
            val matchesAuthor = selectedAuthorFilterId == null || tx.createdBy == selectedAuthorFilterId
            matchesTab && matchesSearch && matchesCategory && matchesAuthor
        }.let { list ->
            when (sortOrder) {
                MovementSortOrder.DATE_DESC -> list.sortedWith(
                    compareByDescending<Transaction> { it.occurredOnEpochDay }
                        .thenByDescending { it.createdAtMillis }
                )
                MovementSortOrder.DATE_ASC -> list.sortedWith(
                    compareBy<Transaction> { it.occurredOnEpochDay }
                        .thenBy { it.createdAtMillis }
                )
                MovementSortOrder.AMOUNT_DESC -> list.sortedByDescending { it.amountCents }
                MovementSortOrder.AMOUNT_ASC -> list.sortedBy { it.amountCents }
            }
        }
    }

    val approvedIncomeCents = remember(filteredTransactions) {
        filteredTransactions
            .filter { it.type == TransactionType.INCOME && it.approvalStatus == ApprovalStatus.APPROVED }
            .sumOf { it.amountCents }
    }
    val approvedExpenseCents = remember(filteredTransactions) {
        filteredTransactions
            .filter { it.type == TransactionType.EXPENSE && it.approvalStatus == ApprovalStatus.APPROVED }
            .sumOf { it.amountCents }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Banner de bandeja de aprobaciones si hay pendientes
            if (uiState.pendingApprovalsCount > 0) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(FinanceTheme.colors.pendingSoft)
                            .clickable { selectedFilter = MovementFilterTab.PENDING }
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
                                text = "${uiState.pendingApprovalsCount} pendiente(s) de aprobación",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = FinanceTheme.colors.pending
                            )
                            Text(
                                text = if (activeMember.role.canApproveRecords) {
                                    "Toca aquí para revisar y aprobar o rechazar."
                                } else {
                                    "En espera de revisión por un Admin."
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = FinanceTheme.colors.textMuted
                            )
                        }
                    }
                }
            }

            // Buscador
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Buscar servicio, pago, fijo, fecha o nota...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = FinanceTheme.colors.textMuted
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Limpiar búsqueda",
                                    tint = FinanceTheme.colors.textMuted
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = FinanceTheme.inputShape,
                    colors = FinanceTheme.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Control segmentado de tipo / estado (ancho completo)
            item {
                Surface(
                    color = FinanceTheme.colors.surfaceCard,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, FinanceTheme.colors.outlineGhost),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MovementFilterTab.entries.forEach { tab ->
                            val isSelected = selectedFilter == tab
                            val showBadge = tab == MovementFilterTab.PENDING && totalPendingChipCount > 0
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isSelected) FinanceTheme.colors.accent
                                        else androidx.compose.ui.graphics.Color.Transparent
                                    )
                                    .clickable { selectedFilter = tab }
                                    .padding(horizontal = 4.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (isSelected) FinanceTheme.colors.onAccent else FinanceTheme.colors.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (showBadge) {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(
                                                    if (isSelected) FinanceTheme.colors.onAccent.copy(alpha = 0.20f)
                                                    else FinanceTheme.colors.pendingSoft
                                                )
                                                .padding(horizontal = 5.dp, vertical = 1.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = totalPendingChipCount.toString(),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSelected) FinanceTheme.colors.onAccent else FinanceTheme.colors.pending
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Filtros secundarios: Categoría, Usuario (si es compartido) y Orden (ancho completo)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CategoryFilterDropdown(
                        categories = uiState.categories,
                        selectedCategoryId = selectedCategoryFilterId,
                        onSelect = { selectedCategoryFilterId = it },
                        modifier = Modifier.weight(1f)
                    )
                    if (uiState.members.size > 1 || selectedAuthorFilterId != null) {
                        MemberFilterDropdown(
                            members = uiState.members,
                            selectedAuthorId = selectedAuthorFilterId,
                            onSelect = { selectedAuthorFilterId = it },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    SortOrderChip(
                        current = sortOrder,
                        onSelect = { sortOrder = it },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Mini resumen de totales del filtro
            item {
                FinanceCard {
                    if (selectedFilter == MovementFilterTab.PENDING) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "Pendiente por pagar",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = FinanceTheme.colors.textMuted
                                )
                                Text(
                                    text = currency.formatCents(pendingOccurrencesRemainingCents),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = FinanceTheme.colors.pending
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Por aprobar",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = FinanceTheme.colors.textMuted
                                )
                                Text(
                                    text = "${filteredTransactions.size} mov.",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = FinanceTheme.colors.textPrimary
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "Ingresos aprobados",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = FinanceTheme.colors.textMuted
                                )
                                Text(
                                    text = currency.formatCents(approvedIncomeCents),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = FinanceTheme.colors.positive
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Gastos aprobados",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = FinanceTheme.colors.textMuted
                                )
                                Text(
                                    text = currency.formatCents(approvedExpenseCents),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = FinanceTheme.colors.negative
                                )
                            }
                        }
                        if (pendingOccurrencesRemainingCents > 0L) {
                            Spacer(modifier = Modifier.height(8.dp))
                            HorizontalDivider(color = FinanceTheme.colors.outlineGhost)
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Fijos pendientes en este filtro",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = FinanceTheme.colors.textMuted
                                )
                                Text(
                                    text = currency.formatCents(pendingOccurrencesRemainingCents),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = FinanceTheme.colors.pending
                                )
                            }
                        }
                    }
                }
            }

            if (filteredTransactions.isEmpty() && filteredPendingOccurrences.isEmpty()) {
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
                                text = "Sin movimientos",
                                style = MaterialTheme.typography.titleMedium,
                                color = FinanceTheme.colors.textPrimary
                            )
                            Text(
                                text = if (activeMember.role.canCreateRecords) {
                                    "Usa el botón + para registrar tu primer ingreso o gasto."
                                } else {
                                    "Aún no hay registros que coincidan con los filtros."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = FinanceTheme.colors.textMuted
                            )
                        }
                    }
                }
            } else {
                items(filteredPendingOccurrences, key = { "occ_${it.id}" }) { occ ->
                    val category = categoriesById[occ.categoryId]
                    val tpl = templatesById[occ.templateId]
                    val isIncome = tpl?.type == TransactionType.INCOME
                    PendingOccurrenceMovementCard(
                        occurrence = occ,
                        isIncome = isIncome,
                        currency = currency,
                        category = category,
                        todayEpochDay = todayEpochDay,
                        canPay = activeMember.role.canCreateRecords,
                        onPayClick = { payingOccurrence = occ }
                    )
                }

                items(filteredTransactions, key = { it.id }) { tx ->
                    val category = categoriesById[tx.categoryId]
                    val method = methodsById[tx.paymentMethodId]
                    val canReview = FinanceRules.canReviewTransaction(tx, activeMember.role)

                    TransactionRowCard(
                        transaction = tx,
                        currency = currency,
                        category = category,
                        paymentMethod = method,
                        canReview = canReview,
                        onClick = { detailTransaction = tx },
                        onApprove = { onReviewTransaction(tx.id, true, null) },
                        onReject = { rejectingTransaction = tx }
                    )
                }
            }
        }

        if (activeMember.role.canCreateRecords) {
            FloatingActionButton(
                onClick = { showCreateSheet = true },
                containerColor = FinanceTheme.colors.accent,
                contentColor = FinanceTheme.colors.onAccent,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Nuevo movimiento"
                )
            }
        }
    }

    if (showCreateSheet) {
        TransactionFormSheet(
            currency = currency,
            categories = uiState.categories,
            paymentMethods = uiState.paymentMethods,
            actorRole = activeMember.role,
            initialDraft = createDraft,
            onSaveDraft = onSaveCreateDraft,
            onDismiss = { showCreateSheet = false },
            onSubmit = { type, desc, cents, epochDay, catId, pmId, isBilled, notes ->
                onSaveCreateDraft(null)
                onCreateTransaction(type, desc, cents, epochDay, catId, pmId, isBilled, notes)
                showCreateSheet = false
            }
        )
    }

    editingTransaction?.let { txToEdit ->
        TransactionFormSheet(
            currency = currency,
            categories = uiState.categories,
            paymentMethods = uiState.paymentMethods,
            actorRole = activeMember.role,
            editingTransaction = txToEdit,
            onDismiss = { editingTransaction = null },
            onSubmit = { type, desc, cents, epochDay, catId, pmId, isBilled, notes ->
                onUpdateTransaction(txToEdit.id, type, desc, cents, epochDay, catId, pmId, isBilled, notes)
                editingTransaction = null
            }
        )
    }

    detailTransaction?.let { tx ->
        val category = categoriesById[tx.categoryId]
        val method = methodsById[tx.paymentMethodId]
        val canEdit = FinanceRules.canEditTransaction(tx, activeMember.userId, activeMember.role)
        val canDelete = FinanceRules.canDeleteTransaction(tx, activeMember.userId, activeMember.role)
        val canReview = FinanceRules.canReviewTransaction(tx, activeMember.role)

        TransactionDetailSheet(
            transaction = tx,
            currency = currency,
            category = category,
            paymentMethod = method,
            canEdit = canEdit,
            canDelete = canDelete,
            canReview = canReview,
            onDismiss = { detailTransaction = null },
            onEdit = {
                detailTransaction = null
                editingTransaction = tx
            },
            onDelete = {
                detailTransaction = null
                deletingTransaction = tx
            },
            onApprove = {
                detailTransaction = null
                onReviewTransaction(tx.id, true, null)
            },
            onReject = {
                detailTransaction = null
                rejectingTransaction = tx
            }
        )
    }

    rejectingTransaction?.let { tx ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { rejectingTransaction = null },
            containerColor = FinanceTheme.colors.surfaceCard,
            title = {
                Text(
                    text = "Rechazar movimiento",
                    style = MaterialTheme.typography.titleLarge,
                    color = FinanceTheme.colors.textPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "\"${tx.description}\" (${currency.formatCents(tx.amountCents)})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FinanceTheme.colors.textMuted
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Motivo (opcional)") },
                        shape = FinanceTheme.inputShape,
                        colors = FinanceTheme.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReviewTransaction(tx.id, false, reason)
                        rejectingTransaction = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FinanceTheme.colors.negative,
                        contentColor = androidx.compose.ui.graphics.Color.White
                    ),
                    shape = FinanceTheme.inputShape
                ) {
                    Text("Rechazar")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { rejectingTransaction = null },
                    shape = FinanceTheme.inputShape
                ) {
                    Text("Cancelar")
                }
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
                onRecordOccurrencePayment(occ.id, amountCents, lateFeeCents, paidOn, methodId, isBilled, notes)
                payingOccurrence = null
            }
        )
    }

    deletingTransaction?.let { tx ->
        AlertDialog(
            onDismissRequest = { deletingTransaction = null },
            containerColor = FinanceTheme.colors.surfaceCard,
            title = {
                Text(
                    text = "Eliminar movimiento",
                    style = MaterialTheme.typography.titleLarge,
                    color = FinanceTheme.colors.textPrimary
                )
            },
            text = {
                Text(
                    text = "¿Seguro que deseas eliminar \"${tx.description}\" por ${currency.formatCents(tx.amountCents)}? Esta acción no se puede deshacer.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = FinanceTheme.colors.textMuted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteTransaction(tx.id)
                        deletingTransaction = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FinanceTheme.colors.negative,
                        contentColor = androidx.compose.ui.graphics.Color.White
                    ),
                    shape = FinanceTheme.inputShape
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { deletingTransaction = null },
                    shape = FinanceTheme.inputShape
                ) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun PendingOccurrenceMovementCard(
    occurrence: RecurringOccurrence,
    isIncome: Boolean,
    currency: CurrencyCode,
    category: Category?,
    todayEpochDay: Long,
    canPay: Boolean,
    onPayClick: () -> Unit
) {
    val catColor = category?.let { CategoryIconHelper.parseColor(it.colorHex) }
        ?: FinanceTheme.colors.accent
    val remainingCents = (occurrence.expectedAmountCents - occurrence.paidAmountCents).coerceAtLeast(0L)
    val signedRemaining = if (isIncome) remainingCents else -remainingCents
    val isOverdue = !isIncome && occurrence.isOverdue(todayEpochDay)
    val dueLabel = remember(occurrence.dueDateEpochDay) {
        LocalDate.ofEpochDay(occurrence.dueDateEpochDay).format(movementDateFmt)
    }

    FinanceCard(onClick = if (canPay) onPayClick else null) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(catColor.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = CategoryIconHelper.iconFor(category?.iconKey ?: "category"),
                    contentDescription = null,
                    tint = catColor,
                    modifier = Modifier.size(21.dp)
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
                    text = "${category?.name ?: "Fijo"} · ${if (isIncome) "Ingreso fijo" else "Gasto fijo"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = FinanceTheme.colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${if (isIncome) "Esperado" else "Vence"}: $dueLabel",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isOverdue) FinanceTheme.colors.negative else FinanceTheme.colors.textMuted
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = currency.formatCents(signedRemaining, showSign = true),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isIncome) FinanceTheme.colors.positive else FinanceTheme.colors.pending
                )
                Spacer(modifier = Modifier.height(4.dp))
                StatusPill(
                    text = when {
                        isOverdue -> "Vencido"
                        occurrence.status == OccurrenceStatus.PARTIAL -> "Parcial"
                        else -> "Pendiente"
                    },
                    textColor = if (isOverdue) FinanceTheme.colors.negative else FinanceTheme.colors.pending,
                    backgroundColor = if (isOverdue) FinanceTheme.colors.negativeSoft else FinanceTheme.colors.pendingSoft
                )
            }
        }

        if (canPay) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onPayClick,
                shape = FinanceTheme.inputShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isIncome) "Confirmar ingreso" else "Registrar gasto")
            }
        }
    }
}

@Composable
private fun TransactionRowCard(
    transaction: Transaction,
    currency: CurrencyCode,
    category: Category?,
    paymentMethod: PaymentMethod?,
    canReview: Boolean,
    onClick: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    val catColor = category?.let { CategoryIconHelper.parseColor(it.colorHex) }
        ?: FinanceTheme.colors.accent
    val signedAmount = if (transaction.type == TransactionType.INCOME) {
        transaction.amountCents
    } else {
        -transaction.amountCents
    }
    val amountColor = if (transaction.type == TransactionType.INCOME) {
        FinanceTheme.colors.positive
    } else {
        FinanceTheme.colors.negative
    }
    val dateLabel = remember(transaction.occurredOnEpochDay) {
        LocalDate.ofEpochDay(transaction.occurredOnEpochDay).format(movementDateFmt)
    }

    FinanceCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(catColor.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = CategoryIconHelper.iconFor(category?.iconKey ?: "category"),
                    contentDescription = null,
                    tint = catColor,
                    modifier = Modifier.size(21.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = transaction.description,
                    style = MaterialTheme.typography.titleMedium,
                    color = FinanceTheme.colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${category?.name ?: "Categoría"} · ${paymentMethod?.name ?: "Método"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = FinanceTheme.colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$dateLabel · ${transaction.createdByName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = FinanceTheme.colors.textMuted
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = currency.formatCents(signedAmount, showSign = true),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = amountColor
                )
                if (transaction.type == TransactionType.EXPENSE) {
                    Spacer(modifier = Modifier.height(4.dp))
                    StatusPill(
                        text = if (transaction.isBilled) "Facturado" else "No facturado",
                        textColor = if (transaction.isBilled) FinanceTheme.colors.accentContent else FinanceTheme.colors.textMuted,
                        backgroundColor = if (transaction.isBilled) FinanceTheme.colors.accentSoft else FinanceTheme.colors.surfaceElevated
                    )
                }
                if (transaction.approvalStatus != ApprovalStatus.APPROVED) {
                    Spacer(modifier = Modifier.height(4.dp))
                    ApprovalStatusPill(status = transaction.approvalStatus)
                }
            }
        }

        if (transaction.approvalStatus == ApprovalStatus.REJECTED && !transaction.rejectionReason.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Motivo: ${transaction.rejectionReason}",
                style = MaterialTheme.typography.labelMedium,
                color = FinanceTheme.colors.negative
            )
        }

        if (canReview) {
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = FinanceTheme.colors.outlineGhost)
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onReject,
                    shape = FinanceTheme.inputShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = FinanceTheme.colors.negative,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Rechazar", color = FinanceTheme.colors.negative)
                }
                Button(
                    onClick = onApprove,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FinanceTheme.colors.positive,
                        contentColor = androidx.compose.ui.graphics.Color.Black
                    ),
                    shape = FinanceTheme.inputShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Aprobar")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransactionDetailSheet(
    transaction: Transaction,
    currency: CurrencyCode,
    category: Category?,
    paymentMethod: PaymentMethod?,
    canEdit: Boolean,
    canDelete: Boolean,
    canReview: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit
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
                Text(
                    text = transaction.description,
                    style = MaterialTheme.typography.titleLarge,
                    color = FinanceTheme.colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                ApprovalStatusPill(status = transaction.approvalStatus)
            }

            val signed = if (transaction.type == TransactionType.INCOME) transaction.amountCents else -transaction.amountCents
            Text(
                text = currency.formatCents(signed, showSign = true),
                style = MaterialTheme.typography.headlineMedium,
                color = if (transaction.type == TransactionType.INCOME) FinanceTheme.colors.positive else FinanceTheme.colors.negative
            )

            HorizontalDivider(color = FinanceTheme.colors.outlineGhost)

            DetailField("Tipo", if (transaction.type == TransactionType.INCOME) "Ingreso" else "Gasto")
            if (transaction.type == TransactionType.EXPENSE) {
                DetailField("Facturación", if (transaction.isBilled) "Facturado" else "No facturado")
            }
            DetailField("Fecha", LocalDate.ofEpochDay(transaction.occurredOnEpochDay).format(movementDateFmt))
            DetailField("Categoría", category?.name ?: "—")
            DetailField("Método de pago", paymentMethod?.name ?: "—")
            DetailField("Registrado por", transaction.createdByName)
            if (transaction.notes.isNotBlank()) {
                DetailField("Observaciones", transaction.notes)
            }
            val rejectionReason = transaction.rejectionReason
            if (!rejectionReason.isNullOrBlank()) {
                DetailField("Motivo de rechazo", rejectionReason)
            }

            if (canReview) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onReject,
                        shape = FinanceTheme.inputShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Rechazar", color = FinanceTheme.colors.negative)
                    }
                    Button(
                        onClick = onApprove,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = FinanceTheme.colors.positive,
                            contentColor = androidx.compose.ui.graphics.Color.Black
                        ),
                        shape = FinanceTheme.inputShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Aprobar")
                    }
                }
            }

            if (canEdit || canDelete) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (canEdit) {
                        OutlinedButton(
                            onClick = onEdit,
                            shape = FinanceTheme.inputShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Editar")
                        }
                    }
                    if (canDelete) {
                        OutlinedButton(
                            onClick = onDelete,
                            shape = FinanceTheme.inputShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = FinanceTheme.colors.negative,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Eliminar", color = FinanceTheme.colors.negative)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun DetailField(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = FinanceTheme.colors.textMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = FinanceTheme.colors.textPrimary
        )
    }
}

@Composable
private fun ApprovalStatusPill(status: ApprovalStatus) {
    when (status) {
        ApprovalStatus.APPROVED -> StatusPill(
            text = "Aprobado",
            textColor = FinanceTheme.colors.positive,
            backgroundColor = FinanceTheme.colors.positiveSoft
        )
        ApprovalStatus.PENDING_APPROVAL -> StatusPill(
            text = "Pendiente",
            textColor = FinanceTheme.colors.pending,
            backgroundColor = FinanceTheme.colors.pendingSoft
        )
        ApprovalStatus.REJECTED -> StatusPill(
            text = "Rechazado",
            textColor = FinanceTheme.colors.negative,
            backgroundColor = FinanceTheme.colors.negativeSoft
        )
    }
}

@Composable
private fun SortOrderChip(
    current: MovementSortOrder,
    onSelect: (MovementSortOrder) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        FinanceFilterButton(
            icon = Icons.Rounded.SwapVert,
            label = current.label,
            active = current != MovementSortOrder.DATE_DESC,
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth()
        )
        FinanceDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            MovementSortOrder.entries.forEach { order ->
                val isSelected = order == current
                DropdownMenuItem(
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.SwapVert,
                            contentDescription = null,
                            tint = if (isSelected) FinanceTheme.colors.accentContent else FinanceTheme.colors.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    text = {
                        Text(
                            text = order.label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) FinanceTheme.colors.accentContent else FinanceTheme.colors.textPrimary
                        )
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = FinanceTheme.colors.accentContent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else null,
                    onClick = {
                        expanded = false
                        onSelect(order)
                    }
                )
            }
        }
    }
}
