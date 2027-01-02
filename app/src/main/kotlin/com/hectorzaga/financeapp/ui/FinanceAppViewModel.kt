// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.hectorzaga.financeapp.data.preferences.LocalPreferencesStore
import com.hectorzaga.financeapp.data.remote.WorkerSyncClient
import com.hectorzaga.financeapp.domain.model.AccountBackupSnapshot
import com.hectorzaga.financeapp.domain.model.ActivityLog
import com.hectorzaga.financeapp.domain.model.AppThemePreferences
import com.hectorzaga.financeapp.domain.model.ApprovalStatus
import com.hectorzaga.financeapp.domain.model.Category
import com.hectorzaga.financeapp.domain.model.CurrencyCode
import com.hectorzaga.financeapp.domain.model.InviteLinkResult
import com.hectorzaga.financeapp.domain.model.LocalUserProfile
import com.hectorzaga.financeapp.domain.model.NotificationPreferences
import com.hectorzaga.financeapp.domain.model.OccurrencePayment
import com.hectorzaga.financeapp.domain.model.PaymentMethod
import com.hectorzaga.financeapp.domain.model.RecurringFrequency
import com.hectorzaga.financeapp.domain.model.RecurringOccurrence
import com.hectorzaga.financeapp.domain.model.RecurringTemplate
import com.hectorzaga.financeapp.domain.model.RemoteInvitePreview
import com.hectorzaga.financeapp.domain.model.ThemeMode
import com.hectorzaga.financeapp.domain.model.Transaction
import com.hectorzaga.financeapp.domain.model.TransactionType
import com.hectorzaga.financeapp.domain.model.Workspace
import com.hectorzaga.financeapp.domain.model.WorkspaceMember
import com.hectorzaga.financeapp.domain.model.WorkspacePeriod
import com.hectorzaga.financeapp.domain.model.WorkspaceRole
import com.hectorzaga.financeapp.domain.model.WorkspaceSnapshot
import com.hectorzaga.financeapp.domain.repository.FinanceRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.YearMonth
import java.util.UUID

data class FinanceAppUiState(
    val isReady: Boolean = false,
    val localProfile: LocalUserProfile = LocalUserProfile("", "Usuario"),
    val themePreferences: AppThemePreferences = AppThemePreferences(),
    val notificationPreferences: NotificationPreferences = NotificationPreferences(),
    val workerBaseUrl: String = LocalPreferencesStore.DEFAULT_WORKER_URL,
    val isSyncBusy: Boolean = false,
    val activeInviteLink: InviteLinkResult? = null,
    val pendingInvitePreview: RemoteInvitePreview? = null,
    val workspaces: List<Workspace> = emptyList(),
    val activeWorkspace: Workspace? = null,
    val members: List<WorkspaceMember> = emptyList(),
    val activeMember: WorkspaceMember? = null,
    val workspacePeriods: List<WorkspacePeriod> = emptyList(),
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
    private val preferences: LocalPreferencesStore,
    private val syncClient: WorkerSyncClient,
    private val onScheduleReminders: () -> Unit = {}
) : ViewModel() {

    private val backupJson = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _isSyncBusy = MutableStateFlow(false)
    private val _activeInviteLink = MutableStateFlow<InviteLinkResult?>(null)
    private val _pendingInvitePreview = MutableStateFlow<RemoteInvitePreview?>(null)
    private val _isForeground = MutableStateFlow(true)
    private val _pendingApprovalsPromptArmed = MutableStateFlow(true)
    val pendingApprovalsPromptArmed: StateFlow<Boolean> = _pendingApprovalsPromptArmed
    private var pendingPromptTimeoutJob: Job? = null
    private var autoSyncDebounceJob: Job? = null
    private var lastKnownRevisionByRoom = mutableMapOf<String, Int>()
    @Volatile
    private var isSilentSyncRunning = false

    private val _transactionDraft = MutableStateFlow<TransactionFormDraft?>(null)
    val transactionDraft: StateFlow<TransactionFormDraft?> = _transactionDraft

    private val _recurringDraft = MutableStateFlow<RecurringTemplateFormDraft?>(null)
    val recurringDraft: StateFlow<RecurringTemplateFormDraft?> = _recurringDraft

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

    private val periodsFlow = activeWorkspaceFlow.flatMapLatest { ws ->
        if (ws == null) flowOf(emptyList()) else repository.observeWorkspacePeriods(ws.id)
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
        activeWorkspaceFlow
    ) { profile, theme, workspaces, activeWs ->
        BaseSlice(profile, theme, workspaces, activeWs)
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
        occurrencePaymentsFlow,
        periodsFlow
    ) { templates, occurrences, payments, periods ->
        RecurringSlice(templates, occurrences, payments, periods)
    }

    private val syncStateFlow = combine(
        preferences.workerBaseUrl,
        _isSyncBusy,
        _activeInviteLink,
        _pendingInvitePreview,
        preferences.notificationPreferences
    ) { url, busy, invite, preview, notifPrefs ->
        SyncSlice(url, busy, invite, preview, notifPrefs)
    }

    val uiState: StateFlow<FinanceAppUiState> = combine(
        baseStateFlow,
        coreDataFlow,
        recurringDataFlow,
        syncStateFlow
    ) { base, core, rec, sync ->
        val activeMember = core.members.firstOrNull { it.userId == base.profile.userId }
            ?: base.activeWorkspace?.let { ws ->
                WorkspaceMember(
                    workspaceId = ws.id,
                    userId = base.profile.userId,
                    displayName = base.profile.displayName,
                    role = if (ws.createdBy == base.profile.userId) WorkspaceRole.ADMIN else WorkspaceRole.VIEWER,
                    joinedAtMillis = ws.createdAtMillis,
                    avatarIconKey = base.profile.avatarIconKey
                )
            }
        val pendingCount = core.transactions.count { it.approvalStatus == ApprovalStatus.PENDING_APPROVAL }

        FinanceAppUiState(
            isReady = base.activeWorkspace != null,
            localProfile = base.profile,
            themePreferences = base.theme,
            notificationPreferences = sync.notificationPreferences,
            workerBaseUrl = sync.workerBaseUrl,
            isSyncBusy = sync.isBusy,
            activeInviteLink = sync.activeInviteLink,
            pendingInvitePreview = sync.pendingInvitePreview,
            workspaces = base.workspaces,
            activeWorkspace = base.activeWorkspace,
            members = core.members,
            activeMember = activeMember,
            workspacePeriods = rec.periods,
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
            preferences.consumePendingMigratedOldUserId()?.let { oldUserId ->
                repository.migrateLocalUserId(
                    oldUserId = oldUserId,
                    newUserId = profile.userId,
                    displayName = profile.displayName,
                    avatarIconKey = profile.avatarIconKey
                )
            }
            val defaultWs = repository.ensureDefaultWorkspace(
                ownerUserId = profile.userId,
                ownerName = profile.displayName,
                ownerAvatarIconKey = profile.avatarIconKey
            )
            val targetWsId = preferences.activeWorkspaceId.value ?: defaultWs.id.also {
                preferences.setActiveWorkspaceId(it)
            }
            val now = YearMonth.now()
            repository.ensureCurrentMonthPeriodIfInitialized(targetWsId, now.year, now.monthValue)
        }
        startForegroundAutoSyncLoop()
        armPendingApprovalsPrompt()
    }

    fun setAppForeground(inForeground: Boolean) {
        val wasForeground = _isForeground.value
        _isForeground.value = inForeground
        if (inForeground && !wasForeground) {
            armPendingApprovalsPrompt()
            scheduleAutoSync(debounceMs = 250L)
        } else if (!inForeground) {
            pendingPromptTimeoutJob?.cancel()
            _pendingApprovalsPromptArmed.value = false
        }
    }

    private fun armPendingApprovalsPrompt() {
        _pendingApprovalsPromptArmed.value = true
        pendingPromptTimeoutJob?.cancel()
        pendingPromptTimeoutJob = viewModelScope.launch {
            delay(8_000L)
            _pendingApprovalsPromptArmed.value = false
        }
    }

    fun consumePendingApprovalsPrompt() {
        pendingPromptTimeoutJob?.cancel()
        _pendingApprovalsPromptArmed.value = false
    }

    private fun startForegroundAutoSyncLoop() {
        viewModelScope.launch {
            while (isActive) {
                val intervalMs = if (_activeInviteLink.value != null) 3_000L else 6_000L
                delay(intervalMs)
                if (!_isForeground.value) continue
                val ws = uiState.value.activeWorkspace ?: continue
                if (ws.inviteCode.isNullOrBlank()) continue
                if (_isSyncBusy.value || isSilentSyncRunning) continue
                pollRemoteRoomState()
            }
        }
    }

    private fun scheduleAutoSync(debounceMs: Long = 600L) {
        val ws = uiState.value.activeWorkspace ?: return
        if (ws.inviteCode.isNullOrBlank()) return
        autoSyncDebounceJob?.cancel()
        autoSyncDebounceJob = viewModelScope.launch {
            delay(debounceMs)
            performSync(silent = true)
        }
    }

    private suspend fun pollRemoteRoomState() {
        val state = uiState.value
        val ws = state.activeWorkspace ?: return
        val roomCode = ws.inviteCode ?: return
        val actor = state.activeMember ?: return
        if (isSilentSyncRunning || _isSyncBusy.value) return

        isSilentSyncRunning = true
        try {
            val result = syncClient.fetchRoomState(state.workerBaseUrl, roomCode)
            result.onSuccess { remote ->
                val lastRev = lastKnownRevisionByRoom[roomCode]
                if (lastRev == null || remote.revision != lastRev) {
                    val previousMembersById = state.members.associateBy { it.userId }
                    val previousMemberIds = previousMembersById.keys
                    val removedIds = remote.snapshot.removedMemberIds.toSet()
                    repository.importOrMergeWorkspaceSnapshot(
                        snapshot = remote.snapshot,
                        localUserId = state.localProfile.userId,
                        localDisplayName = state.localProfile.displayName,
                        localAvatarIconKey = state.localProfile.avatarIconKey,
                        assignedRoleIfJoining = actor.role,
                        remoteInviteCode = roomCode
                    )
                    lastKnownRevisionByRoom[roomCode] = remote.revision

                    if (lastRev != null && state.localProfile.userId in removedIds) {
                        _messages.tryEmit("Ya no formas parte de \"${ws.name}\"")
                    } else if (lastRev != null) {
                        val newMembers = remote.snapshot.members.filter {
                            it.userId !in previousMemberIds &&
                                it.userId !in removedIds &&
                                it.userId != state.localProfile.userId
                        }
                        if (newMembers.isNotEmpty()) {
                            val names = newMembers.joinToString(", ") { it.displayName }
                            _messages.tryEmit("Se unió $names al espacio")
                        } else {
                            val currentIds = remote.snapshot.members.map { it.userId }.toSet()
                            val departed = previousMembersById.values.filter {
                                it.userId !in currentIds && it.userId != state.localProfile.userId
                            }
                            if (departed.isNotEmpty()) {
                                val names = departed.joinToString(", ") { it.displayName }
                                _messages.tryEmit("$names salió del espacio")
                            }
                        }
                    }
                }
            }
        } finally {
            isSilentSyncRunning = false
        }
    }

    fun selectWorkspace(workspaceId: String) {
        preferences.setActiveWorkspaceId(workspaceId)
        val now = YearMonth.now()
        viewModelScope.launch {
            repository.ensureCurrentMonthPeriodIfInitialized(workspaceId, now.year, now.monthValue)
            delay(150L)
            scheduleAutoSync(debounceMs = 200L)
        }
    }

    fun createPeriod(yearMonth: YearMonth) {
        val state = uiState.value
        val ws = state.activeWorkspace ?: return
        val actor = state.activeMember ?: return
        viewModelScope.launch {
            repository.createWorkspacePeriod(
                workspaceId = ws.id,
                year = yearMonth.year,
                month = yearMonth.monthValue,
                actorId = actor.userId,
                actorName = actor.displayName
            )
            scheduleAutoSync()
            _messages.tryEmit("Período ${String.format("%02d/%04d", yearMonth.monthValue, yearMonth.year)} creado")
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
                ownerName = profile.displayName,
                ownerAvatarIconKey = profile.avatarIconKey
            )
            preferences.setActiveWorkspaceId(created.id)
            _messages.tryEmit("Espacio \"${created.name}\" creado")
        }
    }

    fun deleteWorkspace(workspaceId: String) {
        val state = uiState.value
        val target = state.workspaces.firstOrNull { it.id == workspaceId } ?: return
        val isRemoteShared = !target.inviteCode.isNullOrBlank()
        if (state.workspaces.size <= 1 && !isRemoteShared) {
            _messages.tryEmit("Debes mantener al menos un espacio financiero.")
            return
        }
        val profile = preferences.userProfile.value
        viewModelScope.launch {
            runCatching {
                val roomCode = target.inviteCode
                if (!roomCode.isNullOrBlank()) {
                    // Notificar al servidor por UID que este usuario salió del espacio para que desaparezca en todos los dispositivos
                    syncClient.leaveRoom(
                        baseUrl = state.workerBaseUrl,
                        roomCode = roomCode,
                        actorId = profile.userId,
                        actorName = profile.displayName
                    )
                    lastKnownRevisionByRoom.remove(roomCode)
                }

                val fallbackId = state.workspaces.firstOrNull { it.id != workspaceId }?.id
                    ?: repository.createWorkspace(
                        name = "Personal",
                        currency = CurrencyCode.PEN,
                        isShared = false,
                        ownerUserId = profile.userId,
                        ownerName = profile.displayName,
                        ownerAvatarIconKey = profile.avatarIconKey
                    ).id

                repository.deleteWorkspace(workspaceId)
                if (state.activeWorkspace?.id == workspaceId) {
                    preferences.setActiveWorkspaceId(fallbackId)
                }
            }.onSuccess {
                _messages.tryEmit(
                    if (isRemoteShared) "Saliste de \"${target.name}\""
                    else "Espacio \"${target.name}\" eliminado"
                )
            }.onFailure { err ->
                _messages.tryEmit("No se pudo eliminar el espacio: ${err.message}")
            }
        }
    }

    fun renameActiveWorkspace(newName: String) {
        val state = uiState.value
        val ws = state.activeWorkspace ?: return
        val actor = state.activeMember ?: return
        if (!actor.role.canManageWorkspace) return
        val trimmed = newName.trim()
        if (trimmed.isEmpty() || trimmed == ws.name) return

        viewModelScope.launch {
            repository.renameWorkspace(ws.id, trimmed, actor.userId, actor.displayName)
            scheduleAutoSync()
            _messages.tryEmit("Espacio renombrado a \"$trimmed\"")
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
            scheduleAutoSync()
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
            scheduleAutoSync()
        }
    }

    // Categorías
    fun createCategory(name: String, description: String, iconKey: String, colorHex: String, type: TransactionType) {
        val state = uiState.value
        val ws = state.activeWorkspace ?: return
        val actor = state.activeMember ?: return
        if (!actor.role.canManageWorkspace) return

        viewModelScope.launch {
            runCatching {
                repository.createCategory(ws.id, name, description, iconKey, colorHex, type, actor.userId, actor.displayName)
            }.onSuccess {
                scheduleAutoSync()
                _messages.tryEmit("Categoría \"${it.name}\" creada")
            }
                .onFailure { _messages.tryEmit(it.message ?: "No se pudo crear la categoría") }
        }
    }

    fun updateCategory(categoryId: String, name: String, description: String, iconKey: String, colorHex: String) {
        val actor = uiState.value.activeMember ?: return
        if (!actor.role.canManageWorkspace) return
        viewModelScope.launch {
            runCatching {
                repository.updateCategory(categoryId, name, description, iconKey, colorHex, actor.userId, actor.displayName)
            }.onSuccess {
                scheduleAutoSync()
                _messages.tryEmit("Categoría actualizada")
            }
                .onFailure { _messages.tryEmit(it.message ?: "No se pudo actualizar la categoría") }
        }
    }

    fun toggleCategoryActive(categoryId: String, isActive: Boolean) {
        val actor = uiState.value.activeMember ?: return
        if (!actor.role.canManageWorkspace) return
        viewModelScope.launch {
            repository.setCategoryActive(categoryId, isActive, actor.userId, actor.displayName)
            scheduleAutoSync()
            _messages.tryEmit(if (isActive) "Categoría activada" else "Categoría desactivada")
        }
    }

    fun deleteCategoryIfUnused(categoryId: String) {
        val actor = uiState.value.activeMember ?: return
        if (!actor.role.canManageWorkspace) return
        viewModelScope.launch {
            val deleted = repository.deleteCategoryIfUnused(categoryId, actor.userId, actor.displayName)
            if (deleted) scheduleAutoSync()
            _messages.tryEmit(
                if (deleted) "Categoría eliminada"
                else "Tiene movimientos asociados. Desactívala en lugar de eliminarla."
            )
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
                repository.createPaymentMethod(ws.id, name, iconKey, actor.userId, actor.displayName)
            }.onSuccess {
                scheduleAutoSync()
                _messages.tryEmit("Método \"${it.name}\" agregado")
            }
                .onFailure { _messages.tryEmit(it.message ?: "No se pudo crear el método de pago") }
        }
    }

    fun updatePaymentMethod(paymentMethodId: String, name: String, iconKey: String) {
        val actor = uiState.value.activeMember ?: return
        if (!actor.role.canManageWorkspace) return
        viewModelScope.launch {
            runCatching {
                repository.updatePaymentMethod(paymentMethodId, name, iconKey, actor.userId, actor.displayName)
            }.onSuccess {
                scheduleAutoSync()
                _messages.tryEmit("Método de pago actualizado")
            }
                .onFailure { _messages.tryEmit(it.message ?: "No se pudo actualizar el método de pago") }
        }
    }

    fun togglePaymentMethodActive(paymentMethodId: String, isActive: Boolean) {
        val actor = uiState.value.activeMember ?: return
        if (!actor.role.canManageWorkspace) return
        viewModelScope.launch {
            repository.setPaymentMethodActive(paymentMethodId, isActive, actor.userId, actor.displayName)
            scheduleAutoSync()
            _messages.tryEmit(if (isActive) "Método activado" else "Método desactivado")
        }
    }

    fun deletePaymentMethodIfUnused(paymentMethodId: String) {
        val actor = uiState.value.activeMember ?: return
        if (!actor.role.canManageWorkspace) return
        viewModelScope.launch {
            val deleted = repository.deletePaymentMethodIfUnused(paymentMethodId, actor.userId, actor.displayName)
            if (deleted) scheduleAutoSync()
            _messages.tryEmit(
                if (deleted) "Método de pago eliminado"
                else "Tiene movimientos asociados. Desactívalo en lugar de eliminarlo."
            )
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
        isBilled: Boolean,
        notes: String
    ) {
        val state = uiState.value
        val ws = state.activeWorkspace ?: return
        val actor = state.activeMember ?: return
        viewModelScope.launch {
            runCatching {
                repository.createTransaction(
                    ws.id, type, description, amountCents, occurredOnEpochDay,
                    categoryId, paymentMethodId, isBilled, notes, actor.userId, actor.displayName, actor.role
                )
            }.onSuccess { created ->
                scheduleAutoSync()
                val msg = if (created.approvalStatus == ApprovalStatus.PENDING_APPROVAL) {
                    "Movimiento enviado para aprobación del Admin"
                } else {
                    "Movimiento registrado"
                }
                _messages.tryEmit(msg)
            }.onFailure { _messages.tryEmit(it.message ?: "No se pudo registrar el movimiento") }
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
        isBilled: Boolean,
        notes: String
    ) {
        val actor = uiState.value.activeMember ?: return
        viewModelScope.launch {
            runCatching {
                repository.updateTransaction(
                    transactionId, type, description, amountCents, occurredOnEpochDay,
                    categoryId, paymentMethodId, isBilled, notes, actor.userId, actor.displayName, actor.role
                )
            }.onSuccess {
                scheduleAutoSync()
                _messages.tryEmit("Movimiento actualizado")
            }
                .onFailure { _messages.tryEmit(it.message ?: "No se pudo actualizar el movimiento") }
        }
    }

    fun deleteTransaction(transactionId: String) {
        val actor = uiState.value.activeMember ?: return
        viewModelScope.launch {
            runCatching {
                repository.deleteTransaction(transactionId, actor.userId, actor.displayName, actor.role)
            }.onSuccess {
                scheduleAutoSync()
                _messages.tryEmit("Movimiento eliminado")
            }
                .onFailure { _messages.tryEmit(it.message ?: "No se pudo eliminar el movimiento") }
        }
    }

    fun reviewTransaction(transactionId: String, approve: Boolean, rejectionReason: String? = null) {
        val actor = uiState.value.activeMember ?: return
        if (!actor.role.canApproveRecords) return
        viewModelScope.launch {
            repository.reviewTransaction(transactionId, approve, rejectionReason, actor.userId, actor.displayName)
            scheduleAutoSync()
            _messages.tryEmit(if (approve) "Movimiento aprobado" else "Movimiento rechazado")
        }
    }

    fun approveAllPendingTransactions() {
        val state = uiState.value
        val actor = state.activeMember ?: return
        if (!actor.role.canApproveRecords) return
        val pendingIds = state.transactions
            .filter { it.approvalStatus == ApprovalStatus.PENDING_APPROVAL }
            .map { it.id }
        if (pendingIds.isEmpty()) return

        viewModelScope.launch {
            for (txId in pendingIds) {
                repository.reviewTransaction(
                    transactionId = txId,
                    approve = true,
                    rejectionReason = null,
                    reviewerId = actor.userId,
                    reviewerName = actor.displayName
                )
            }
            scheduleAutoSync()
            val message = if (pendingIds.size == 1) {
                "1 movimiento aprobado"
            } else {
                "${pendingIds.size} movimientos aprobados"
            }
            _messages.tryEmit(message)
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
        secondDueDayOfMonth: Int?,
        lateFeeCents: Long,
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
                    secondDueDayOfMonth = secondDueDayOfMonth,
                    lateFeeCents = lateFeeCents,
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
                onScheduleReminders()
                scheduleAutoSync()
                _messages.tryEmit(
                    if (type == TransactionType.INCOME) "Ingreso fijo creado" else "Gasto recurrente creado"
                )
            }.onFailure { _messages.tryEmit(it.message ?: "No se pudo crear el compromiso recurrente") }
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
        secondDueDayOfMonth: Int?,
        lateFeeCents: Long,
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
                    secondDueDayOfMonth = secondDueDayOfMonth,
                    lateFeeCents = lateFeeCents,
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
                onScheduleReminders()
                scheduleAutoSync()
                _messages.tryEmit("Plantilla actualizada (historial preservado)")
            }.onFailure { _messages.tryEmit(it.message ?: "No se pudo actualizar la plantilla") }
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
            scheduleAutoSync()
            _messages.tryEmit(if (isActive) "Plantilla reactivada" else "Plantilla pausada")
        }
    }

    fun recordOccurrencePayment(
        occurrenceId: String,
        amountCents: Long,
        lateFeeCents: Long,
        paidOnEpochDay: Long,
        paymentMethodId: String,
        isBilled: Boolean,
        notes: String
    ) {
        val actor = uiState.value.activeMember ?: return
        viewModelScope.launch {
            runCatching {
                repository.recordOccurrencePayment(
                    occurrenceId = occurrenceId,
                    amountCents = amountCents,
                    lateFeeCents = lateFeeCents,
                    paidOnEpochDay = paidOnEpochDay,
                    paymentMethodId = paymentMethodId,
                    isBilled = isBilled,
                    notes = notes,
                    actorId = actor.userId,
                    actorName = actor.displayName,
                    actorRole = actor.role
                )
            }.onSuccess { payment ->
                scheduleAutoSync()
                _messages.tryEmit(
                    if (payment.approvalStatus == ApprovalStatus.PENDING_APPROVAL) {
                        "Registro enviado para aprobación del Admin"
                    } else {
                        "Registro confirmado correctamente"
                    }
                )
            }.onFailure { _messages.tryEmit(it.message ?: "No se pudo registrar el movimiento") }
        }
    }

    fun setOccurrenceCancelled(occurrenceId: String, cancelled: Boolean) {
        val actor = uiState.value.activeMember ?: return
        if (!actor.role.canManageWorkspace) return
        viewModelScope.launch {
            repository.setOccurrenceCancelled(occurrenceId, cancelled, actor.userId, actor.displayName)
            scheduleAutoSync()
            _messages.tryEmit(if (cancelled) "Obligación cancelada" else "Obligación reabierta")
        }
    }

    fun voidOccurrencePayment(paymentId: String) {
        val actor = uiState.value.activeMember ?: return
        if (!actor.role.canManageWorkspace) return
        viewModelScope.launch {
            repository.voidOccurrencePayment(paymentId, actor.userId, actor.displayName)
            scheduleAutoSync()
            _messages.tryEmit("Pago anulado y movimiento revertido")
        }
    }

    // Fase 6: Vinculación remota (Cloudflare Worker) y respaldo JSON
    fun createRemoteInvite(assignedRole: WorkspaceRole) {
        val state = uiState.value
        val ws = state.activeWorkspace ?: return
        val actor = state.activeMember ?: return
        if (!actor.role.canManageWorkspace) return
        if (_isSyncBusy.value) return

        viewModelScope.launch {
            _isSyncBusy.value = true
            try {
                val snapshot = repository.exportWorkspaceSnapshot(ws.id)
                    ?: throw IllegalStateException("No se pudo preparar el espacio para compartir.")
                val result = syncClient.createInvite(
                    baseUrl = state.workerBaseUrl,
                    existingCode = ws.inviteCode,
                    assignedRole = assignedRole,
                    hostUserId = actor.userId,
                    hostDisplayName = actor.displayName,
                    snapshot = snapshot
                )
                result.onSuccess { invite ->
                    repository.linkWorkspaceInviteCode(ws.id, invite.code, actor.userId, actor.displayName)
                    lastKnownRevisionByRoom[invite.code] = invite.revision
                    _activeInviteLink.value = invite
                    _messages.tryEmit("Enlace remoto listo (${invite.code})")
                }.onFailure { err ->
                    _messages.tryEmit(err.message ?: "Error al conectar con el Worker")
                }
            } catch (e: Exception) {
                _messages.tryEmit(e.message ?: "No se pudo generar la invitación")
            } finally {
                _isSyncBusy.value = false
            }
        }
    }

    fun dismissInviteLink() {
        _activeInviteLink.value = null
    }

    fun resolveRemoteInvite(rawCodeOrUrl: String) {
        if (_isSyncBusy.value) return
        val baseUrl = uiState.value.workerBaseUrl
        viewModelScope.launch {
            _isSyncBusy.value = true
            try {
                syncClient.fetchInvite(baseUrl, rawCodeOrUrl)
                    .onSuccess { preview ->
                        _pendingInvitePreview.value = preview
                    }
                    .onFailure { err ->
                        _messages.tryEmit(err.message ?: "No se encontró la invitación")
                    }
            } finally {
                _isSyncBusy.value = false
            }
        }
    }

    fun confirmJoinPendingInvite() {
        val preview = _pendingInvitePreview.value ?: return
        val profile = uiState.value.localProfile
        val baseUrl = uiState.value.workerBaseUrl

        viewModelScope.launch {
            _isSyncBusy.value = true
            try {
                val joinedWs = repository.importOrMergeWorkspaceSnapshot(
                    snapshot = preview.snapshot,
                    localUserId = profile.userId,
                    localDisplayName = profile.displayName,
                    localAvatarIconKey = profile.avatarIconKey,
                    assignedRoleIfJoining = preview.assignedRole,
                    remoteInviteCode = preview.code,
                    isJoiningViaInvite = true
                )
                preferences.setActiveWorkspaceId(joinedWs.id)
                _pendingInvitePreview.value = null

                // Notificar al Worker que este dispositivo se unió como miembro
                val updatedSnapshot = repository.exportWorkspaceSnapshot(joinedWs.id)
                if (updatedSnapshot != null) {
                    syncClient.syncWorkspace(
                        baseUrl = baseUrl,
                        roomCode = preview.code,
                        actorId = profile.userId,
                        actorName = profile.displayName,
                        actorRole = preview.assignedRole,
                        localSnapshot = updatedSnapshot,
                        isJoin = true
                    ).onSuccess { remote ->
                        lastKnownRevisionByRoom[preview.code] = remote.revision
                    }
                }
                _messages.tryEmit("Te uniste a \"${joinedWs.name}\" como ${preview.assignedRole.name}")
            } catch (e: Exception) {
                _messages.tryEmit(e.message ?: "No se pudo completar la unión")
            } finally {
                _isSyncBusy.value = false
            }
        }
    }

    fun dismissPendingInvite() {
        _pendingInvitePreview.value = null
    }

    fun syncActiveWorkspace() {
        viewModelScope.launch {
            performSync(silent = false)
        }
    }

    private suspend fun performSync(silent: Boolean) {
        val state = uiState.value
        val ws = state.activeWorkspace ?: return
        val roomCode = ws.inviteCode ?: return
        val actor = state.activeMember ?: return
        if (silent) {
            if (isSilentSyncRunning || _isSyncBusy.value) return
            isSilentSyncRunning = true
        } else {
            if (_isSyncBusy.value) return
            _isSyncBusy.value = true
        }

        try {
            val localSnapshot = repository.exportWorkspaceSnapshot(ws.id)
                ?: throw IllegalStateException("No se pudo leer el espacio local.")
            val result = syncClient.syncWorkspace(
                baseUrl = state.workerBaseUrl,
                roomCode = roomCode,
                actorId = actor.userId,
                actorName = actor.displayName,
                actorRole = actor.role,
                localSnapshot = localSnapshot
            )
            result.onSuccess { remote ->
                val previousMemberIds = state.members.map { it.userId }.toSet()
                val removedIds = remote.snapshot.removedMemberIds.toSet()
                val lastRev = lastKnownRevisionByRoom[roomCode]
                repository.importOrMergeWorkspaceSnapshot(
                    snapshot = remote.snapshot,
                    localUserId = state.localProfile.userId,
                    localDisplayName = state.localProfile.displayName,
                    localAvatarIconKey = state.localProfile.avatarIconKey,
                    assignedRoleIfJoining = actor.role,
                    remoteInviteCode = roomCode
                )
                lastKnownRevisionByRoom[roomCode] = remote.revision
                if (!silent) {
                    _messages.tryEmit("Espacio sincronizado con el servidor")
                } else {
                    val newMembers = remote.snapshot.members.filter {
                        it.userId !in previousMemberIds &&
                            it.userId !in removedIds &&
                            it.userId != state.localProfile.userId
                    }
                    if (lastRev != null && newMembers.isNotEmpty()) {
                        val names = newMembers.joinToString(", ") { it.displayName }
                        _messages.tryEmit("Se unió $names al espacio")
                    }
                }
            }.onFailure { err ->
                if (!silent) {
                    _messages.tryEmit(err.message ?: "Error al sincronizar")
                }
            }
        } catch (e: Exception) {
            if (!silent) {
                _messages.tryEmit(e.message ?: "Error al sincronizar")
            }
        } finally {
            if (silent) {
                isSilentSyncRunning = false
            } else {
                _isSyncBusy.value = false
            }
        }
    }

    fun updateWorkerBaseUrl(url: String) {
        preferences.updateWorkerBaseUrl(url)
        _messages.tryEmit("URL del Worker guardada")
    }

    fun testWorkerConnection() {
        if (_isSyncBusy.value) return
        val baseUrl = uiState.value.workerBaseUrl
        viewModelScope.launch {
            _isSyncBusy.value = true
            try {
                syncClient.checkHealth(baseUrl)
                    .onSuccess { service -> _messages.tryEmit("Conexión OK ($service)") }
                    .onFailure { err -> _messages.tryEmit("Sin conexión: ${err.message}") }
            } finally {
                _isSyncBusy.value = false
            }
        }
    }

    fun exportActiveWorkspaceBackup(onJsonReady: (workspaceName: String, jsonText: String) -> Unit) {
        val ws = uiState.value.activeWorkspace ?: return
        viewModelScope.launch {
            val snapshot = repository.exportWorkspaceSnapshot(ws.id)
            if (snapshot == null) {
                _messages.tryEmit("No se pudo exportar el espacio.")
            } else {
                val cleanSnapshot = snapshot.copy(backupType = "workspace", ownerProfile = null)
                val encoded = backupJson.encodeToString(cleanSnapshot)
                onJsonReady(ws.name, encoded)
            }
        }
    }

    fun exportAccountBackup(onJsonReady: (fileLabel: String, jsonText: String) -> Unit) {
        val state = uiState.value
        viewModelScope.launch {
            val snapshots = state.workspaces.mapNotNull { ws ->
                repository.exportWorkspaceSnapshot(ws.id)?.copy(
                    backupType = "workspace",
                    ownerProfile = null
                )
            }
            if (snapshots.isEmpty()) {
                _messages.tryEmit("No hay espacios para exportar.")
                return@launch
            }
            val accountBackup = AccountBackupSnapshot(
                backupType = "account",
                version = 1,
                exportedAtMillis = System.currentTimeMillis(),
                profile = state.localProfile,
                themePreferences = state.themePreferences,
                notificationPreferences = state.notificationPreferences,
                workerBaseUrl = state.workerBaseUrl,
                activeWorkspaceId = state.activeWorkspace?.id,
                workspaces = snapshots
            )
            val encoded = backupJson.encodeToString(accountBackup)
            onJsonReady(state.localProfile.displayName, encoded)
        }
    }

    fun importWorkspaceBackupJson(jsonText: String) {
        if (looksLikeAccountBackup(jsonText)) {
            importAccountBackupJson(jsonText)
            return
        }
        val profile = preferences.userProfile.value
        viewModelScope.launch {
            runCatching {
                val rawSnapshot = backupJson.decodeFromString<WorkspaceSnapshot>(jsonText)
                val oldOwnerId = rawSnapshot.ownerProfile?.userId
                val normalizedSnapshot = if (!oldOwnerId.isNullOrBlank() && oldOwnerId != profile.userId) {
                    remapSnapshotUserId(
                        snapshot = rawSnapshot,
                        oldUserId = oldOwnerId,
                        newUserId = profile.userId,
                        newDisplayName = profile.displayName,
                        newAvatarIconKey = profile.avatarIconKey
                    )
                } else {
                    rawSnapshot
                }
                val imported = repository.importOrMergeWorkspaceSnapshot(
                    snapshot = normalizedSnapshot,
                    localUserId = profile.userId,
                    localDisplayName = profile.displayName,
                    localAvatarIconKey = profile.avatarIconKey,
                    assignedRoleIfJoining = WorkspaceRole.ADMIN,
                    remoteInviteCode = normalizedSnapshot.workspace.inviteCode
                )
                preferences.setActiveWorkspaceId(imported.id)
                imported
            }.onSuccess { ws ->
                _messages.tryEmit("Espacio importado: \"${ws.name}\"")
            }.onFailure { err ->
                _messages.tryEmit("Archivo de respaldo inválido: ${err.message}")
            }
        }
    }

    fun importAccountBackupJson(jsonText: String) {
        if (!looksLikeAccountBackup(jsonText)) {
            importWorkspaceBackupJson(jsonText)
            return
        }
        viewModelScope.launch {
            runCatching {
                val backup = backupJson.decodeFromString<AccountBackupSnapshot>(jsonText)
                val localUserId = preferences.userProfile.value.userId
                val restoredName = backup.profile.displayName.trim()
                val restoredIcon = backup.profile.avatarIconKey.trim().ifEmpty { "person" }

                preferences.updateProfile(restoredName, restoredIcon)
                preferences.updateThemePreferences { backup.themePreferences }
                preferences.updateNotificationPreferences { backup.notificationPreferences }
                if (backup.workerBaseUrl.isNotBlank()) {
                    preferences.updateWorkerBaseUrl(backup.workerBaseUrl)
                }
                onScheduleReminders()

                var firstImportedId: String? = null
                var importedCount = 0
                for (wsSnapshot in backup.workspaces) {
                    val remapped = if (backup.profile.userId.isNotBlank() && backup.profile.userId != localUserId) {
                        remapSnapshotUserId(
                            snapshot = wsSnapshot,
                            oldUserId = backup.profile.userId,
                            newUserId = localUserId,
                            newDisplayName = restoredName,
                            newAvatarIconKey = restoredIcon
                        )
                    } else {
                        wsSnapshot
                    }
                    val imported = repository.importOrMergeWorkspaceSnapshot(
                        snapshot = remapped,
                        localUserId = localUserId,
                        localDisplayName = restoredName,
                        localAvatarIconKey = restoredIcon,
                        assignedRoleIfJoining = WorkspaceRole.ADMIN,
                        remoteInviteCode = remapped.workspace.inviteCode
                    )
                    if (firstImportedId == null) firstImportedId = imported.id
                    importedCount += 1
                }

                val targetActiveId = backup.activeWorkspaceId
                    ?.takeIf { id -> backup.workspaces.any { it.workspace.id == id } }
                    ?: firstImportedId
                if (targetActiveId != null) {
                    preferences.setActiveWorkspaceId(targetActiveId)
                }
                importedCount
            }.onSuccess { count ->
                _messages.tryEmit("Cuenta restaurada ($count espacio(s))")
                syncAllLinkedWorkspaces()
            }.onFailure { err ->
                _messages.tryEmit("Respaldo de cuenta inválido: ${err.message}")
            }
        }
    }

    private fun looksLikeAccountBackup(jsonText: String): Boolean {
        val trimmed = jsonText.trim()
        return trimmed.contains("\"backupType\"") && trimmed.contains("\"account\"") ||
            (trimmed.contains("\"workspaces\"") && trimmed.contains("\"profile\""))
    }

    private fun remapSnapshotUserId(
        snapshot: WorkspaceSnapshot,
        oldUserId: String,
        newUserId: String,
        newDisplayName: String,
        newAvatarIconKey: String
    ): WorkspaceSnapshot {
        fun mapId(id: String): String = if (id == oldUserId) newUserId else id
        fun mapNullableId(id: String?): String? = if (id == oldUserId) newUserId else id

        val remappedMembers = snapshot.members
            .map { m ->
                if (m.userId == oldUserId) {
                    m.copy(
                        userId = newUserId,
                        displayName = newDisplayName,
                        avatarIconKey = newAvatarIconKey
                    )
                } else {
                    m
                }
            }
            .associateBy { it.userId }
            .values
            .toList()

        return snapshot.copy(
            workspace = snapshot.workspace.copy(createdBy = mapId(snapshot.workspace.createdBy)),
            members = remappedMembers,
            removedMemberIds = snapshot.removedMemberIds.filterNot { it == oldUserId || it == newUserId },
            transactions = snapshot.transactions.map { tx ->
                tx.copy(
                    createdBy = mapId(tx.createdBy),
                    createdByName = if (tx.createdBy == oldUserId) newDisplayName else tx.createdByName,
                    reviewedBy = mapNullableId(tx.reviewedBy)
                )
            },
            recurringTemplates = snapshot.recurringTemplates.map { t ->
                t.copy(
                    createdBy = mapId(t.createdBy),
                    responsibleUserId = mapNullableId(t.responsibleUserId)
                )
            },
            recurringOccurrences = snapshot.recurringOccurrences.map { o ->
                o.copy(responsibleUserId = mapNullableId(o.responsibleUserId))
            },
            occurrencePayments = snapshot.occurrencePayments.map { p ->
                p.copy(createdBy = mapId(p.createdBy))
            },
            activityLogs = snapshot.activityLogs.map { l ->
                l.copy(
                    actorId = mapId(l.actorId),
                    actorName = if (l.actorId == oldUserId) newDisplayName else l.actorName
                )
            }
        )
    }

    private fun syncAllLinkedWorkspaces() {
        val state = uiState.value
        val profile = preferences.userProfile.value
        val baseUrl = state.workerBaseUrl
        val linkedWorkspaces = state.workspaces.filter { !it.inviteCode.isNullOrBlank() }
        if (linkedWorkspaces.isEmpty()) return

        viewModelScope.launch {
            for (ws in linkedWorkspaces) {
                val roomCode = ws.inviteCode ?: continue
                val snapshot = repository.exportWorkspaceSnapshot(ws.id) ?: continue
                val selfRole = snapshot.members.firstOrNull { it.userId == profile.userId }?.role
                    ?: WorkspaceRole.VIEWER
                syncClient.syncWorkspace(
                    baseUrl = baseUrl,
                    roomCode = roomCode,
                    actorId = profile.userId,
                    actorName = profile.displayName,
                    actorRole = selfRole,
                    localSnapshot = snapshot
                ).onSuccess { remote ->
                    lastKnownRevisionByRoom[roomCode] = remote.revision
                    repository.importOrMergeWorkspaceSnapshot(
                        snapshot = remote.snapshot,
                        localUserId = profile.userId,
                        localDisplayName = profile.displayName,
                        localAvatarIconKey = profile.avatarIconKey,
                        assignedRoleIfJoining = selfRole,
                        remoteInviteCode = roomCode
                    )
                }
            }
        }
    }

    fun updateThemePreferences(transform: (AppThemePreferences) -> AppThemePreferences) {
        preferences.updateThemePreferences(transform)
    }

    fun updateNotificationPreferences(transform: (NotificationPreferences) -> NotificationPreferences) {
        preferences.updateNotificationPreferences(transform)
        onScheduleReminders()
    }

    fun saveTransactionDraft(draft: TransactionFormDraft?) {
        _transactionDraft.value = draft?.takeIf { it.hasContent() }
    }

    fun saveRecurringDraft(draft: RecurringTemplateFormDraft?) {
        _recurringDraft.value = draft?.takeIf { it.hasContent() }
    }

    fun updateProfile(name: String, avatarIconKey: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val cleanIcon = avatarIconKey.trim().ifEmpty { "person" }
        preferences.updateProfile(trimmed, cleanIcon)
        val state = uiState.value
        val ws = state.activeWorkspace
        val localUserId = state.localProfile.userId
        viewModelScope.launch {
            if (ws != null) {
                repository.updateMemberProfile(
                    workspaceId = ws.id,
                    targetUserId = localUserId,
                    newDisplayName = trimmed,
                    newAvatarIconKey = cleanIcon,
                    updateAllWorkspaces = true,
                    actorId = localUserId,
                    actorName = trimmed
                )
            }
            syncAllLinkedWorkspaces()
        }
        _messages.tryEmit("Perfil actualizado")
    }

    fun emitMessage(message: String) {
        _messages.tryEmit(message)
    }

    private data class BaseSlice(
        val profile: LocalUserProfile,
        val theme: AppThemePreferences,
        val workspaces: List<Workspace>,
        val activeWorkspace: Workspace?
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
        val payments: List<OccurrencePayment>,
        val periods: List<WorkspacePeriod>
    )

    private data class SyncSlice(
        val workerBaseUrl: String,
        val isBusy: Boolean,
        val activeInviteLink: InviteLinkResult?,
        val pendingInvitePreview: RemoteInvitePreview?,
        val notificationPreferences: NotificationPreferences
    )

    companion object {
        fun factory(
            repository: FinanceRepository,
            preferences: LocalPreferencesStore,
            syncClient: WorkerSyncClient,
            onScheduleReminders: () -> Unit = {}
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                FinanceAppViewModel(repository, preferences, syncClient, onScheduleReminders) as T
        }
    }
}
