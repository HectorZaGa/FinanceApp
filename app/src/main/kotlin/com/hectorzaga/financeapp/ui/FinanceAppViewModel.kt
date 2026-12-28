package com.hectorzaga.financeapp.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.hectorzaga.financeapp.data.preferences.LocalPreferencesStore
import com.hectorzaga.financeapp.domain.model.ActivityLog
import com.hectorzaga.financeapp.domain.model.AppThemePreferences
import com.hectorzaga.financeapp.domain.model.Category
import com.hectorzaga.financeapp.domain.model.CurrencyCode
import com.hectorzaga.financeapp.domain.model.LocalUserProfile
import com.hectorzaga.financeapp.domain.model.PaymentMethod
import com.hectorzaga.financeapp.domain.model.ThemeMode
import com.hectorzaga.financeapp.domain.model.Workspace
import com.hectorzaga.financeapp.domain.model.WorkspaceMember
import com.hectorzaga.financeapp.domain.model.WorkspaceRole
import com.hectorzaga.financeapp.domain.repository.FinanceRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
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
    val activityLogs: List<ActivityLog> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class FinanceAppViewModel(
    private val repository: FinanceRepository,
    private val preferences: LocalPreferencesStore
) : ViewModel() {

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

    private val activityLogsFlow = activeWorkspaceFlow.flatMapLatest { ws ->
        if (ws == null) flowOf(emptyList()) else repository.observeActivityLogs(ws.id, limit = 20)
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

    val uiState: StateFlow<FinanceAppUiState> = combine(
        baseStateFlow,
        membersFlow,
        categoriesFlow,
        paymentMethodsFlow,
        activityLogsFlow
    ) { base, members, categories, methods, logs ->
        val activeUserId = base.actorOverrideUserId ?: base.profile.userId
        val activeMember = members.firstOrNull { it.userId == activeUserId }
            ?: members.firstOrNull { it.userId == base.profile.userId }
            ?: members.firstOrNull()

        FinanceAppUiState(
            isReady = base.activeWorkspace != null,
            localProfile = base.profile,
            themePreferences = base.theme,
            workspaces = base.workspaces,
            activeWorkspace = base.activeWorkspace,
            members = members,
            activeMember = activeMember,
            categories = categories,
            paymentMethods = methods,
            activityLogs = logs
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

    fun updateThemeMode(mode: ThemeMode) {
        preferences.updateThemeMode(mode)
    }

    fun updateProfileName(name: String) {
        preferences.updateDisplayName(name)
    }

    private data class BaseSlice(
        val profile: LocalUserProfile,
        val theme: AppThemePreferences,
        val workspaces: List<Workspace>,
        val activeWorkspace: Workspace?,
        val actorOverrideUserId: String?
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
