package com.hectorzaga.financeapp.data.preferences

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import com.hectorzaga.financeapp.domain.model.AppThemePreferences
import com.hectorzaga.financeapp.domain.model.LocalUserProfile
import com.hectorzaga.financeapp.domain.model.NotificationPreferences
import com.hectorzaga.financeapp.domain.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

class LocalPreferencesStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Volatile
    private var migratedFromOldUserId: String? = null

    private val _userProfile = MutableStateFlow(loadOrCreateProfile())
    val userProfile: StateFlow<LocalUserProfile> = _userProfile.asStateFlow()

    private val _themePreferences = MutableStateFlow(loadThemePreferences())
    val themePreferences: StateFlow<AppThemePreferences> = _themePreferences.asStateFlow()

    private val _notificationPreferences = MutableStateFlow(loadNotificationPreferences())
    val notificationPreferences: StateFlow<NotificationPreferences> = _notificationPreferences.asStateFlow()

    private val _activeWorkspaceId = MutableStateFlow(prefs.getString(KEY_ACTIVE_WORKSPACE_ID, null))
    val activeWorkspaceId: StateFlow<String?> = _activeWorkspaceId.asStateFlow()

    private val _activeActorOverrideUserId = MutableStateFlow<String?>(null)
    val activeActorOverrideUserId: StateFlow<String?> = _activeActorOverrideUserId.asStateFlow()

    private val _workerBaseUrl = MutableStateFlow(
        prefs.getString(KEY_WORKER_BASE_URL, null)?.takeIf { it.isNotBlank() }
            ?: DEFAULT_WORKER_URL
    )
    val workerBaseUrl: StateFlow<String> = _workerBaseUrl.asStateFlow()

    fun consumePendingMigratedOldUserId(): String? {
        val old = migratedFromOldUserId
        migratedFromOldUserId = null
        return old
    }

    @SuppressLint("HardwareIds")
    private fun deriveStableDeviceUuid(): String? {
        val androidId = runCatching {
            Settings.Secure.getString(appContext.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull()?.trim()?.takeIf { it.isNotEmpty() && it != "9774d56d682e549c" }
        return androidId?.let {
            UUID.nameUUIDFromBytes("financeapp-device:$it".toByteArray(Charsets.UTF_8)).toString()
        }
    }

    private fun resolveDefaultDeviceName(): String {
        val candidates = listOfNotNull(
            runCatching {
                Settings.Global.getString(appContext.contentResolver, Settings.Global.DEVICE_NAME)
            }.getOrNull(),
            runCatching {
                Settings.Secure.getString(appContext.contentResolver, "bluetooth_name")
            }.getOrNull(),
            Build.MODEL?.takeIf { it.isNotBlank() }
        )
        return candidates
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() && !it.equals("unknown", ignoreCase = true) }
            ?.take(32)
            ?: "Usuario"
    }

    private fun loadOrCreateProfile(): LocalUserProfile {
        val existingId = prefs.getString(KEY_USER_ID, null)?.takeIf { it.isNotBlank() }
        val stableDeviceId = deriveStableDeviceUuid()
        val userId = if (stableDeviceId != null) {
            if (existingId != null && existingId != stableDeviceId) {
                migratedFromOldUserId = existingId
            }
            if (existingId != stableDeviceId) {
                prefs.edit().putString(KEY_USER_ID, stableDeviceId).apply()
            }
            stableDeviceId
        } else {
            existingId ?: UUID.randomUUID().toString().also {
                prefs.edit().putString(KEY_USER_ID, it).apply()
            }
        }
        val savedName = prefs.getString(KEY_DISPLAY_NAME, null)?.takeIf { it.isNotBlank() }
        val displayName = savedName ?: resolveDefaultDeviceName().also {
            prefs.edit().putString(KEY_DISPLAY_NAME, it).apply()
        }
        val avatarIconKey = prefs.getString(KEY_AVATAR_ICON, null)?.takeIf { it.isNotBlank() }
            ?: "person"
        return LocalUserProfile(
            userId = userId,
            displayName = displayName,
            avatarIconKey = avatarIconKey
        )
    }

    private fun loadThemePreferences(): AppThemePreferences {
        val rawMode = prefs.getString(KEY_THEME_MODE, ThemeMode.DARK.name) ?: ThemeMode.DARK.name
        // Compatibilidad con versiones previas que guardaban "OLED" como ThemeMode
        val migratedPureBlack = rawMode == "OLED"
        val mode = when (rawMode) {
            "OLED" -> ThemeMode.DARK
            else -> runCatching { ThemeMode.valueOf(rawMode) }.getOrDefault(ThemeMode.DARK)
        }
        val pureBlack = prefs.getBoolean(KEY_PURE_BLACK, migratedPureBlack)
        val dynamicColors = prefs.getBoolean(KEY_DYNAMIC_COLORS, false)
        val accentHex = prefs.getString(KEY_ACCENT_HEX, null)?.takeIf { it.isNotBlank() } ?: "#3B82F6"
        val adaptiveContrast = prefs.getBoolean(KEY_ADAPTIVE_CONTRAST, true)
        val recentRaw = prefs.getString(KEY_RECENT_COLORS, null).orEmpty()
        val recents = recentRaw.split(",").map { it.trim() }.filter { it.startsWith("#") && it.length == 7 }
        val language = prefs.getString(KEY_LANGUAGE, "system")?.takeIf { it.isNotBlank() } ?: "system"

        return AppThemePreferences(
            themeMode = mode,
            pureBlackBackground = pureBlack,
            dynamicColors = dynamicColors,
            accentHex = accentHex,
            adaptiveAccentContrast = adaptiveContrast,
            recentColors = recents,
            language = language
        )
    }

    fun updateDisplayName(newName: String) {
        updateProfile(newName = newName, newAvatarIconKey = _userProfile.value.avatarIconKey)
    }

    fun updateProfile(newName: String, newAvatarIconKey: String) {
        val trimmed = newName.trim().ifEmpty { resolveDefaultDeviceName() }
        val icon = newAvatarIconKey.trim().ifEmpty { "person" }
        prefs.edit()
            .putString(KEY_DISPLAY_NAME, trimmed)
            .putString(KEY_AVATAR_ICON, icon)
            .apply()
        _userProfile.value = _userProfile.value.copy(
            displayName = trimmed,
            avatarIconKey = icon
        )
    }

    fun updateThemePreferences(transform: (AppThemePreferences) -> AppThemePreferences) {
        val updated = transform(_themePreferences.value)
        prefs.edit()
            .putString(KEY_THEME_MODE, updated.themeMode.name)
            .putBoolean(KEY_PURE_BLACK, updated.pureBlackBackground)
            .putBoolean(KEY_DYNAMIC_COLORS, updated.dynamicColors)
            .putString(KEY_ACCENT_HEX, updated.accentHex)
            .putBoolean(KEY_ADAPTIVE_CONTRAST, updated.adaptiveAccentContrast)
            .putString(KEY_RECENT_COLORS, updated.recentColors.joinToString(","))
            .putString(KEY_LANGUAGE, updated.language)
            .apply()
        _themePreferences.value = updated
    }

    private fun loadNotificationPreferences(): NotificationPreferences {
        val raw = prefs.getString(KEY_NOTIFICATION_PREFS, null)
        if (raw.isNullOrBlank()) return NotificationPreferences()
        return runCatching {
            prefsJson.decodeFromString<NotificationPreferences>(raw)
        }.getOrDefault(NotificationPreferences())
    }

    fun updateNotificationPreferences(transform: (NotificationPreferences) -> NotificationPreferences) {
        val updated = transform(_notificationPreferences.value)
        val encoded = prefsJson.encodeToString(updated)
        prefs.edit().putString(KEY_NOTIFICATION_PREFS, encoded).apply()
        _notificationPreferences.value = updated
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
        private const val KEY_AVATAR_ICON = "local_avatar_icon"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_PURE_BLACK = "pure_black_background"
        private const val KEY_DYNAMIC_COLORS = "dynamic_colors"
        private const val KEY_ACCENT_HEX = "accent_hex"
        private const val KEY_ADAPTIVE_CONTRAST = "adaptive_accent_contrast"
        private const val KEY_RECENT_COLORS = "recent_accent_colors"
        private const val KEY_LANGUAGE = "app_language"
        private const val KEY_ACTIVE_WORKSPACE_ID = "active_workspace_id"
        private const val KEY_WORKER_BASE_URL = "worker_base_url"
        private const val KEY_NOTIFICATION_PREFS = "notification_preferences_json"

        private val prefsJson = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        fun readNotificationPreferences(context: Context): NotificationPreferences {
            val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val raw = sp.getString(KEY_NOTIFICATION_PREFS, null)
            if (raw.isNullOrBlank()) return NotificationPreferences()
            return runCatching {
                prefsJson.decodeFromString<NotificationPreferences>(raw)
            }.getOrDefault(NotificationPreferences())
        }
    }
}
