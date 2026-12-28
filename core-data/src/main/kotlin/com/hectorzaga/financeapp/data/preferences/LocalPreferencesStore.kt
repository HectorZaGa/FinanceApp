package com.hectorzaga.financeapp.data.preferences

import android.content.Context
import com.hectorzaga.financeapp.domain.model.AppThemePreferences
import com.hectorzaga.financeapp.domain.model.LocalUserProfile
import com.hectorzaga.financeapp.domain.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class LocalPreferencesStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _userProfile = MutableStateFlow(loadOrCreateProfile())
    val userProfile: StateFlow<LocalUserProfile> = _userProfile.asStateFlow()

    private val _themePreferences = MutableStateFlow(loadThemePreferences())
    val themePreferences: StateFlow<AppThemePreferences> = _themePreferences.asStateFlow()

    private val _activeWorkspaceId = MutableStateFlow(prefs.getString(KEY_ACTIVE_WORKSPACE_ID, null))
    val activeWorkspaceId: StateFlow<String?> = _activeWorkspaceId.asStateFlow()

    /**
     * Permite simular otro miembro local del espacio (Editor / Lector) durante el desarrollo/pruebas.
     * Si es null, se usa el perfil principal del dispositivo.
     */
    private val _activeActorOverrideUserId = MutableStateFlow<String?>(null)
    val activeActorOverrideUserId: StateFlow<String?> = _activeActorOverrideUserId.asStateFlow()

    private val _workerBaseUrl = MutableStateFlow(
        prefs.getString(KEY_WORKER_BASE_URL, null)?.takeIf { it.isNotBlank() }
            ?: DEFAULT_WORKER_URL
    )
    val workerBaseUrl: StateFlow<String> = _workerBaseUrl.asStateFlow()

    private fun loadOrCreateProfile(): LocalUserProfile {
        val existingId = prefs.getString(KEY_USER_ID, null)
        val userId = existingId ?: UUID.randomUUID().toString().also {
            prefs.edit().putString(KEY_USER_ID, it).apply()
        }
        val displayName = prefs.getString(KEY_DISPLAY_NAME, null)?.takeIf { it.isNotBlank() }
            ?: "Administrador"
        return LocalUserProfile(userId = userId, displayName = displayName)
    }

    private fun loadThemePreferences(): AppThemePreferences {
        val modeName = prefs.getString(KEY_THEME_MODE, ThemeMode.DARK.name)
        val mode = runCatching { ThemeMode.valueOf(modeName ?: ThemeMode.DARK.name) }
            .getOrDefault(ThemeMode.DARK)
        val accentHex = prefs.getString(KEY_ACCENT_HEX, null)
        return AppThemePreferences(themeMode = mode, customAccentHex = accentHex)
    }

    fun updateDisplayName(newName: String) {
        val trimmed = newName.trim().ifEmpty { "Administrador" }
        prefs.edit().putString(KEY_DISPLAY_NAME, trimmed).apply()
        _userProfile.value = _userProfile.value.copy(displayName = trimmed)
    }

    fun updateThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _themePreferences.value = _themePreferences.value.copy(themeMode = mode)
    }

    fun setActiveWorkspaceId(workspaceId: String) {
        prefs.edit().putString(KEY_ACTIVE_WORKSPACE_ID, workspaceId).apply()
        _activeWorkspaceId.value = workspaceId
        _activeActorOverrideUserId.value = null
    }

    fun setActiveActorOverride(userId: String?) {
        _activeActorOverrideUserId.value = userId
    }

    fun updateWorkerBaseUrl(url: String) {
        val normalized = url.trim().trimEnd('/').ifEmpty { DEFAULT_WORKER_URL }
        prefs.edit().putString(KEY_WORKER_BASE_URL, normalized).apply()
        _workerBaseUrl.value = normalized
    }

    companion object {
        const val DEFAULT_WORKER_URL = "https://finance.hectorzaga96.workers.dev"
        private const val PREFS_NAME = "finance_app_prefs"
        private const val KEY_USER_ID = "local_user_id"
        private const val KEY_DISPLAY_NAME = "local_display_name"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_ACCENT_HEX = "accent_hex"
        private const val KEY_ACTIVE_WORKSPACE_ID = "active_workspace_id"
        private const val KEY_WORKER_BASE_URL = "worker_base_url"
    }
}
