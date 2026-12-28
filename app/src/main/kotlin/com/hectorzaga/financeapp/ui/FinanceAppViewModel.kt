package com.hectorzaga.financeapp.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.hectorzaga.financeapp.data.preferences.LocalPreferencesStore
import com.hectorzaga.financeapp.domain.model.ActivityLog
import com.hectorzaga.financeapp.domain.model.AppThemePreferences
import com.hectorzaga.financeapp.domain.model.ApprovalStatus
import com.hectorzaga.financeapp.domain.model.Category
import com.hectorzaga.financeapp.domain.model.CurrencyCode
import com.hectorzaga.financeapp.domain.model.LocalUserProfile
import com.hectorzaga.financeapp.domain.model.OccurrencePayment
import com.hectorzaga.financeapp.domain.model.PaymentMethod
import com.hectorzaga.financeapp.domain.model.RecurringFrequency
import com.hectorzaga.financeapp.domain.model.RecurringOccurrence
import com.hectorzaga.financeapp.domain.model.RecurringTemplate
import com.hectorzaga.financeapp.domain.model.ThemeMode
import com.hectorzaga.financeapp.domain.model.Transaction
import com.hectorzaga.financeapp.domain.model.TransactionType
import com.hectorzaga.financeapp.domain.model.Workspace
import com.hectorzaga.financeapp.domain.model.WorkspaceMember
import com.hectorzaga.financeapp.domain.model.WorkspaceRole
import com.hectorzaga.financeapp.domain.repository.FinanceRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.util.UUID

data class FinanceAppUiState(
    val isReady: Boolean = false,
    val localProfile: LocalUserProfile = LocalUserProfile("", "Administrador"),
    val themePreferences: AppThemePreferences = AppThemePreferences(),
    val workspaces: List<Workspace> = emptyList(),
    val activeWorkspace: Workspace? = null,
    val members: List<WorkspaceMember> = emptyList(),
    val activeMember: WorkspaceMember? = null,
    val categories: List<Category> = emptyList(),
    val paymentMethods: List<PaymentMethod> = emptyList(),
    val transactions: List<Transaction> = emptyList(),
    val recurringTemplates: List<RecurringTemplate> = emptyList(),
    val recurringOccurrences: List<RecurringOccurrence> = emptyList(),
    val occurrencePayments: List<OccurrencePayment> = emptyList(),
    val pendingApprovalsCount: Int = 0,
    val activityLogs: List<ActivityLog> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class FinanceAppViewModel(
    private val repository: FinanceRepository,
    private val preferences: LocalPreferencesStore
) : ViewModel() {

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val workspacesFlow = repository.observeWorkspaces()

    private val activeWorkspaceFlow = combine(
        workspacesFlow,
        preferences.activeWorkspaceId
    ) { workspaces, savedId ->
        workspaces.firstOrNull { it.id == savedId } ?: workspaces.firstOrNull()
    }

    private val membersFlow = activeWorkspaceFlow.flatMapLatest { ws ->
        if (ws == null) flowOf(emptyList()) else repository.observeWorkspaceMembers(ws.id)
    }

    private val categoriesFlow = activeWorkspaceFlow.flatMapLatest { ws ->
        if (ws == null) flowOf(emptyList()) else repository.observeCategories(ws.id)
    }

    private val paymentMethodsFlow = activeWorkspaceFlow.flatMapLatest { ws ->
        if (ws == null) flowOf(emptyList()) else repository.observePaymentMethods(ws.id)
    }

    private val transactionsFlow = activeWorkspaceFlow.flatMapLatest { ws ->
        if (ws == null) flowOf(emptyList()) else repository.observeTransactions(ws.id)
    }

    private val recurringTemplatesFlow = activeWorkspaceFlow.flatMapLatest { ws ->
        if (ws == null) flowOf(emptyList()) else repository.observeRecurringTemplates(ws.id)
    }

    private val recurringOccurrencesFlow = activeWorkspaceFlow.flatMapLatest { ws ->
        if (ws == null) flowOf(emptyList()) else repository.observeRecurringOccurrences(ws.id)
    }

    private val occurrencePaymentsFlow = activeWorkspaceFlow.flatMapLatest { ws ->
        if (ws == null) flowOf(emptyList()) else repository.observeOccurrencePayments(ws.id)
    }

    private val activityLogsFlow = activeWorkspaceFlow.flatMapLatest { ws ->
        if (ws == null) flowOf(emptyList()) else repository.observeActivityLogs(ws.id, limit = 30)
    }

    private val baseStateFlow = combine(
        preferences.userProfile,
        preferences.themePreferences,
        workspacesFlow,
        activeWorkspaceFlow,
        preferences.activeActorOverrideUserId
    ) { profile, theme, workspaces, activeWs, actorOverride ->
        BaseSlice(profile, theme, workspaces, activeWs, actorOverride)
    }

    private val coreDataFlow = combine(
        membersFlow,
        categoriesFlow,
        paymentMethodsFlow,
        transactionsFlow,
        activityLogsFlow
    ) { members, categories, methods, transactions, logs ->
        CoreSlice(members, categories, methods, transactions, logs)
    }

    private val recurringDataFlow = combine(
        recurringTemplatesFlow,
        recurringOccurrencesFlow,
        occurrencePaymentsFlow
    ) { templates, occurrences, payments ->
        RecurringSlice(templates, occurrences, payments)
    }

    val uiState: StateFlow<FinanceAppUiState> = combine(
        baseStateFlow,
        coreDataFlow,
        recurringDataFlow
    ) { base, core, rec ->
        val activeUserId = base.actorOverrideUserId ?: base.profile.userId
        val activeMember = core.members.firstOrNull { it.userId == activeUserId }
            ?: core.members.firstOrNull { it.userId == base.profile.userId }
            ?: core.members.firstOrNull()
        val pendingCount = core.transactions.count { it.approvalStatus == ApprovalStatus.PENDING_APPROVAL }

        FinanceAppUiState(
            isReady = base.activeWorkspace != null,
            localProfile = base.profile,
            themePreferences = base.theme,
            workspaces = base.workspaces,
            activeWorkspace = base.activeWorkspace,
            members = core.members,
            activeMember = activeMember,
            categories = core.categories,
            paymentMethods = core.paymentMethods,
            transactions = core.transactions,
            recurringTemplates = rec.templates,
            recurringOccurrences = rec.occurrences,
            occurrencePayments = rec.payments,
            pendingApprovalsCount = pendingCount,
            activityLogs = core.logs
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FinanceAppUiState()
    )

    init {
        viewModelScope.launch {
            val profile = preferences.userProfile.value
            val defaultWs = repository.ensureDefaultWorkspace(profile.userId, profile.displayName)
            if (preferences.activeWorkspaceId.value == null) {
                preferences.setActiveWorkspaceId(defaultWs.id)
            }
            val now = YearMonth.now()
            repository.ensureOccurrencesForMonth(defaultWs.id, now.year, now.monthValue)
        }
    }

    fun selectWorkspace(workspaceId: String) {
        preferences.setActiveWorkspaceId(workspaceId)
        val now = YearMonth.now()
        viewModelScope.launch {
            repository.ensureOccurrencesForMonth(workspaceId, now.year, now.monthValue)
        }
    }

    fun createWorkspace(name: String, currency: CurrencyCode, isShared: Boolean) {
        viewModelScope.launch {
            val profile = preferences.userProfile.value
            val created = repository.createWorkspace(
                name = name,
                currency = currency,
                isShared = isShared,
                ownerUserId = profile.userId,
                ownerName = profile.displayName
            )
            preferences.setActiveWorkspaceId(created.id)
            _messages.tryEmit("Espacio \"${created.name}\" creado")
        }
    }

    fun addMember(displayName: String, role: WorkspaceRole) {
        val state = uiState.value
        val ws = state.activeWorkspace ?: return
        val actor = state.activeMember ?: return
        if (!actor.role.canManageWorkspace) return

        viewModelScope.launch {
            repository.addMember(
                workspaceId = ws.id,
                userId = UUID.randomUUID().toString(),
                displayName = displayName,
                role = role,
                actorId = actor.userId,
                actorName = actor.displayName
            )
            _messages.tryEmit("Miembro agregado")
        }
    }

    fun updateMemberRole(targetUserId: String, newRole: WorkspaceRole) {
        val state = uiState.value
        val ws = state.activeWorkspace ?: return
        val actor = state.activeMember ?: return
        if (!actor.role.canManageWorkspace) return

        viewModelScope.launch {
            repository.updateMemberRole(
                workspaceId = ws.id,
                targetUserId = targetUserId,
                newRole = newRole,
                actorId = actor.userId,
                actorName = actor.displayName
            )
        }
    }

    fun removeMember(targetUserId: String) {
        val state = uiState.value
        val ws = state.activeWorkspace ?: return
        val actor = state.activeMember ?: return
        if (!actor.role.canManageWorkspace) return
        if (targetUserId == state.localProfile.userId) return

        viewModelScope.launch {
            repository.removeMember(
                workspaceId = ws.id,
                targetUserId = targetUserId,
                actorId = actor.userId,
                actorName = actor.displayName
            )
            if (preferences.activeActorOverrideUserId.value == targetUserId) {
                preferences.setActiveActorOverride(null)
            }
        }
    }

    fun switchActiveActor(userId: String) {
        val ownId = preferences.userProfile.value.userId
        preferences.setActiveActorOverride(if (userId == ownId) null else userId)
    }

    // Categorías
    fun createCategory(
        name: String,
        description: String,
        iconKey: String,
        colorHex: String,
        type: TransactionType
    ) {
        val state = uiState.value
        val ws = state.activeWorkspace ?: return
        val actor = state.activeMember ?: return
        if (!actor.role.canManageWorkspace) return

        viewModelScope.launch {
            runCatching {
                repository.createCategory(
                    workspaceId = ws.id,
                    name = name,
                    description = description,
                    iconKey = iconKey,
                    colorHex = colorHex,
                    type = type,
                    actorId = actor.userId,
                    actorName = actor.displayName
                )
            }.onSuccess {
                _messages.tryEmit("Categoría \"${it.name}\" creada")
            }.onFailure {
                _messages.tryEmit(it.message ?: "No se pudo crear la categoría")
            }
        }
    }

    fun updateCategory(
        categoryId: String,
        name: String,
        description: String,
        iconKey: String,
        colorHex: String
    ) {
        val actor = uiState.value.activeMember ?: return
        if (!actor.role.canManageWorkspace) return

        viewModelScope.launch {
            runCatching {
                repository.updateCategory(
                    categoryId = categoryId,
                    name = name,
                    description = description,
                    iconKey = iconKey,
                    colorHex = colorHex,
                    actorId = actor.userId,
                    actorName = actor.displayName
                )
            }.onSuccess {
                _messages.tryEmit("Categoría actualizada")
            }.onFailure {
                _messages.tryEmit(it.message ?: "No se pudo actualizar la categoría")
            }
        }
    }

    fun toggleCategoryActive(categoryId: String, isActive: Boolean) {
        val actor = uiState.value.activeMember ?: return
        if (!actor.role.canManageWorkspace) return

        viewModelScope.launch {
            repository.setCategoryActive(categoryId, isActive, actor.userId, actor.displayName)
            _messages.tryEmit(if (isActive) "Categoría activada" else "Categoría desactivada")
        }
    }

    fun deleteCategoryIfUnused(categoryId: String) {
        val actor = uiState.value.activeMember ?: return
        if (!actor.role.canManageWorkspace) return

        viewModelScope.launch {
            val deleted = repository.deleteCategoryIfUnused(categoryId, actor.userId, actor.displayName)
            if (deleted) {
                _messages.tryEmit("Categoría eliminada")
            } else {
                _messages.tryEmit("Tiene movimientos asociados. Desactívala en lugar de eliminarla.")
            }
        }
    }

    // Métodos de pago
    fun createPaymentMethod(name: String, iconKey: String) {
        val state = uiState.value
        val ws = state.activeWorkspace ?: return
        val actor = state.activeMember ?: return
        if (!actor.role.canManageWorkspace) return

        viewModelScope.launch {
            runCatching {
                repository.createPaymentMethod(
                    workspaceId = ws.id,
                    name = name,
                    iconKey = iconKey,
                    actorId = actor.userId,
                    actorName = actor.displayName
                )
            }.onSuccess {
                _messages.tryEmit("Método \"${it.name}\" agregado")
            }.onFailure {
                _messages.tryEmit(it.message ?: "No se pudo crear el método de pago")
            }
        }
    }

    fun updatePaymentMethod(paymentMethodId: String, name: String, iconKey: String) {
        val actor = uiState.value.activeMember ?: return
        if (!actor.role.canManageWorkspace) return

        viewModelScope.launch {
            runCatching {
                repository.updatePaymentMethod(paymentMethodId, name, iconKey, actor.userId, actor.displayName)
            }.onSuccess {
                _messages.tryEmit("Método de pago actualizado")
            }.onFailure {
                _messages.tryEmit(it.message ?: "No se pudo actualizar el método de pago")
            }
        }
    }

    fun togglePaymentMethodActive(paymentMethodId: String, isActive: Boolean) {
        val actor = uiState.value.activeMember ?: return
        if (!actor.role.canManageWorkspace) return

        viewModelScope.launch {
            repository.setPaymentMethodActive(paymentMethodId, isActive, actor.userId, actor.displayName)
            _messages.tryEmit(if (isActive) "Método activado" else "Método desactivado")
        }
    }

    fun deletePaymentMethodIfUnused(paymentMethodId: String) {
        val actor = uiState.value.activeMember ?: return
        if (!actor.role.canManageWorkspace) return

        viewModelScope.launch {
            val deleted = repository.deletePaymentMethodIfUnused(paymentMethodId, actor.userId, actor.displayName)
            if (deleted) {
                _messages.tryEmit("Método de pago eliminado")
            } else {
                _messages.tryEmit("Tiene movimientos asociados. Desactívalo en lugar de eliminarlo.")
            }
        }
    }

    // Movimientos y aprobaciones
    fun createTransaction(
        type: TransactionType,
        description: String,
        amountCents: Long,
        occurredOnEpochDay: Long,
        categoryId: String,
        paymentMethodId: String,
        notes: String
    ) {
        val state = uiState.value
        val ws = state.activeWorkspace ?: return
        val actor = state.activeMember ?: return

        viewModelScope.launch {
            runCatching {
                repository.createTransaction(
                    workspaceId = ws.id,
                    type = type,
                    description = description,
                    amountCents = amountCents,
                    occurredOnEpochDay = occurredOnEpochDay,
                    categoryId = categoryId,
                    paymentMethodId = paymentMethodId,
                    notes = notes,
                    actorId = actor.userId,
                    actorName = actor.displayName,
                    actorRole = actor.role
                )
            }.onSuccess { created ->
                val msg = if (created.approvalStatus == ApprovalStatus.PENDING_APPROVAL) {
                    "Movimiento enviado para aprobación del Admin"
                } else {
                    "Movimiento registrado"
                }
                _messages.tryEmit(msg)
            }.onFailure {
                _messages.tryEmit(it.message ?: "No se pudo registrar el movimiento")
            }
        }
    }

    fun updateTransaction(
        transactionId: String,
        type: TransactionType,
        description: String,
        amountCents: Long,
        occurredOnEpochDay: Long,
        categoryId: String,
        paymentMethodId: String,
        notes: String
    ) {
        val actor = uiState.value.activeMember ?: return
        viewModelScope.launch {
            runCatching {
                repository.updateTransaction(
                    transactionId = transactionId,
                    type = type,
                    description = description,
                    amountCents = amountCents,
                    occurredOnEpochDay = occurredOnEpochDay,
                    categoryId = categoryId,
                    paymentMethodId = paymentMethodId,
                    notes = notes,
                    actorId = actor.userId,
                    actorName = actor.displayName,
                    actorRole = actor.role
                )
            }.onSuccess {
                _messages.tryEmit("Movimiento actualizado")
            }.onFailure {
                _messages.tryEmit(it.message ?: "No se pudo actualizar el movimiento")
            }
        }
    }

    fun deleteTransaction(transactionId: String) {
        val actor = uiState.value.activeMember ?: return
        viewModelScope.launch {
            runCatching {
                repository.deleteTransaction(
                    transactionId = transactionId,
                    actorId = actor.userId,
                    actorName = actor.displayName,
                    actorRole = actor.role
                )
            }.onSuccess {
                _messages.tryEmit("Movimiento eliminado")
            }.onFailure {
                _messages.tryEmit(it.message ?: "No se pudo eliminar el movimiento")
            }
        }
    }

    fun reviewTransaction(transactionId: String, approve: Boolean, rejectionReason: String? = null) {
        val actor = uiState.value.activeMember ?: return
        if (!actor.role.canApproveRecords) return

        viewModelScope.launch {
            repository.reviewTransaction(
                transactionId = transactionId,
                approve = approve,
                rejectionReason = rejectionReason,
                reviewerId = actor.userId,
                reviewerName = actor.displayName
            )
            _messages.tryEmit(if (approve) "Movimiento aprobado" else "Movimiento rechazado")
        }
    }

    // Gastos fijos / recurrentes
    fun ensureRecurringOccurrencesForMonth(year: Int, month: Int) {
        val ws = uiState.value.activeWorkspace ?: return
        viewModelScope.launch {
            repository.ensureOccurrencesForMonth(ws.id, year, month)
        }
    }

    fun createRecurringTemplate(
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
        responsibleUserId: String?,
        notes: String,
        visibleMonth: YearMonth
    ) {
        val state = uiState.value
        val ws = state.activeWorkspace ?: return
        val actor = state.activeMember ?: return
        if (!actor.role.canManageWorkspace) return

        viewModelScope.launch {
            runCatching {
                repository.createRecurringTemplate(
                    workspaceId = ws.id,
                    type = type,
                    name = name,
                    description = description,
                    expectedAmountCents = expectedAmountCents,
                    categoryId = categoryId,
                    frequency = frequency,
                    customIntervalDays = customIntervalDays,
                    startDateEpochDay = startDateEpochDay,
                    endDateEpochDay = endDateEpochDay,
                    dueDayOfMonth = dueDayOfMonth,
                    responsibleUserId = responsibleUserId,
                    notes = notes,
                    actorId = actor.userId,
                    actorName = actor.displayName
                )
                repository.ensureOccurrencesForMonth(ws.id, visibleMonth.year, visibleMonth.monthValue)
                val nowYm = YearMonth.now()
                if (nowYm != visibleMonth) {
                    repository.ensureOccurrencesForMonth(ws.id, nowYm.year, nowYm.monthValue)
                }
            }.onSuccess {
                _messages.tryEmit("Gasto recurrente creado")
            }.onFailure {
                _messages.tryEmit(it.message ?: "No se pudo crear el gasto recurrente")
            }
        }
    }

    fun updateRecurringTemplate(
        templateId: String,
        name: String,
        description: String,
        expectedAmountCents: Long,
        categoryId: String,
        frequency: RecurringFrequency,
        customIntervalDays: Int?,
        endDateEpochDay: Long?,
        dueDayOfMonth: Int,
        responsibleUserId: String?,
        isActive: Boolean,
        notes: String,
        applyToPendingFromEpochDay: Long?,
        visibleMonth: YearMonth
    ) {
        val state = uiState.value
        val ws = state.activeWorkspace ?: return
        val actor = state.activeMember ?: return
        if (!actor.role.canManageWorkspace) return

        viewModelScope.launch {
            runCatching {
                repository.updateRecurringTemplate(
                    templateId = templateId,
                    name = name,
                    description = description,
                    expectedAmountCents = expectedAmountCents,
                    categoryId = categoryId,
                    frequency = frequency,
                    customIntervalDays = customIntervalDays,
                    endDateEpochDay = endDateEpochDay,
                    dueDayOfMonth = dueDayOfMonth,
                    responsibleUserId = responsibleUserId,
                    isActive = isActive,
                    notes = notes,
                    applyToPendingFromEpochDay = applyToPendingFromEpochDay,
                    actorId = actor.userId,
                    actorName = actor.displayName
                )
                if (isActive) {
                    repository.ensureOccurrencesForMonth(ws.id, visibleMonth.year, visibleMonth.monthValue)
                }
            }.onSuccess {
                _messages.tryEmit("Plantilla actualizada (historial preservado)")
            }.onFailure {
                _messages.tryEmit(it.message ?: "No se pudo actualizar la plantilla")
            }
        }
    }

    fun toggleRecurringTemplateActive(templateId: String, isActive: Boolean, visibleMonth: YearMonth) {
        val state = uiState.value
        val ws = state.activeWorkspace ?: return
        val actor = state.activeMember ?: return
        if (!actor.role.canManageWorkspace) return

        viewModelScope.launch {
            repository.setRecurringTemplateActive(templateId, isActive, actor.userId, actor.displayName)
            if (isActive) {
                repository.ensureOccurrencesForMonth(ws.id, visibleMonth.year, visibleMonth.monthValue)
            }
            _messages.tryEmit(if (isActive) "Plantilla reactivada" else "Plantilla pausada")
        }
    }

    fun recordOccurrencePayment(
        occurrenceId: String,
        amountCents: Long,
        paidOnEpochDay: Long,
        paymentMethodId: String,
        notes: String
    ) {
        val actor = uiState.value.activeMember ?: return
        viewModelScope.launch {
            runCatching {
                repository.recordOccurrencePayment(
                    occurrenceId = occurrenceId,
                    amountCents = amountCents,
                    paidOnEpochDay = paidOnEpochDay,
                    paymentMethodId = paymentMethodId,
                    notes = notes,
                    actorId = actor.userId,
                    actorName = actor.displayName,
                    actorRole = actor.role
                )
            }.onSuccess { payment ->
                val msg = if (payment.approvalStatus == ApprovalStatus.PENDING_APPROVAL) {
                    "Pago enviado para aprobación del Admin"
                } else {
                    "Pago registrado correctamente"
                }
                _messages.tryEmit(msg)
            }.onFailure {
                _messages.tryEmit(it.message ?: "No se pudo registrar el pago")
            }
        }
    }

    fun setOccurrenceCancelled(occurrenceId: String, cancelled: Boolean) {
        val actor = uiState.value.activeMember ?: return
        if (!actor.role.canManageWorkspace) return

        viewModelScope.launch {
            repository.setOccurrenceCancelled(occurrenceId, cancelled, actor.userId, actor.displayName)
            _messages.tryEmit(if (cancelled) "Obligación cancelada" else "Obligación reabierta")
        }
    }

    fun voidOccurrencePayment(paymentId: String) {
        val actor = uiState.value.activeMember ?: return
        if (!actor.role.canManageWorkspace) return

        viewModelScope.launch {
            repository.voidOccurrencePayment(paymentId, actor.userId, actor.displayName)
            _messages.tryEmit("Pago anulado y movimiento revertido")
        }
    }

    fun updateThemeMode(mode: ThemeMode) {
        preferences.updateThemeMode(mode)
    }

    fun updateProfileName(name: String) {
        preferences.updateDisplayName(name)
        _messages.tryEmit("Nombre actualizado")
    }

    fun emitMessage(message: String) {
        _messages.tryEmit(message)
    }

    private data class BaseSlice(
        val profile: LocalUserProfile,
        val theme: AppThemePreferences,
        val workspaces: List<Workspace>,
        val activeWorkspace: Workspace?,
        val actorOverrideUserId: String?
    )

    private data class CoreSlice(
        val members: List<WorkspaceMember>,
        val categories: List<Category>,
        val paymentMethods: List<PaymentMethod>,
        val transactions: List<Transaction>,
        val logs: List<ActivityLog>
    )

    private data class RecurringSlice(
        val templates: List<RecurringTemplate>,
        val occurrences: List<RecurringOccurrence>,
        val payments: List<OccurrencePayment>
    )

    companion object {
        fun factory(
            repository: FinanceRepository,
            preferences: LocalPreferencesStore
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                FinanceAppViewModel(repository, preferences) as T
        }
    }
}
