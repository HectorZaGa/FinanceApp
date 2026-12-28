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
import com.hectorzaga.financeapp.domain.model.PaymentMethod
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

    private val domainDataFlow = combine(
        membersFlow,
        categoriesFlow,
        paymentMethodsFlow,
        transactionsFlow,
        activityLogsFlow
    ) { members, categories, methods, transactions, logs ->
        DomainSlice(members, categories, methods, transactions, logs)
    }

    val uiState: StateFlow<FinanceAppUiState> = combine(
        baseStateFlow,
        domainDataFlow
    ) { base, data ->
        val activeUserId = base.actorOverrideUserId ?: base.profile.userId
        val activeMember = data.members.firstOrNull { it.userId == activeUserId }
            ?: data.members.firstOrNull { it.userId == base.profile.userId }
            ?: data.members.firstOrNull()
        val pendingCount = data.transactions.count { it.approvalStatus == ApprovalStatus.PENDING_APPROVAL }

        FinanceAppUiState(
            isReady = base.activeWorkspace != null,
            localProfile = base.profile,
            themePreferences = base.theme,
            workspaces = base.workspaces,
            activeWorkspace = base.activeWorkspace,
            members = data.members,
            activeMember = activeMember,
            categories = data.categories,
            paymentMethods = data.paymentMethods,
            transactions = data.transactions,
            pendingApprovalsCount = pendingCount,
            activityLogs = data.logs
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
        }
    }

    fun selectWorkspace(workspaceId: String) {
        preferences.setActiveWorkspaceId(workspaceId)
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

    fun updateThemeMode(mode: ThemeMode) {
        preferences.updateThemeMode(mode)
    }

    fun updateProfileName(name: String) {
        preferences.updateDisplayName(name)
        _messages.tryEmit("Nombre actualizado")
    }

    private data class BaseSlice(
        val profile: LocalUserProfile,
        val theme: AppThemePreferences,
        val workspaces: List<Workspace>,
        val activeWorkspace: Workspace?,
        val actorOverrideUserId: String?
    )

    private data class DomainSlice(
        val members: List<WorkspaceMember>,
        val categories: List<Category>,
        val paymentMethods: List<PaymentMethod>,
        val transactions: List<Transaction>,
        val logs: List<ActivityLog>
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
