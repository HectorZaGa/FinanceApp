// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.hectorzaga.financeapp.BuildConfig
import com.hectorzaga.financeapp.domain.model.AppThemePreferences
import com.hectorzaga.financeapp.domain.model.Category
import com.hectorzaga.financeapp.domain.model.NotificationPreferences
import com.hectorzaga.financeapp.domain.model.PaymentMethod
import com.hectorzaga.financeapp.domain.model.TransactionType
import com.hectorzaga.financeapp.ui.FinanceAppUiState
import com.hectorzaga.financeapp.ui.components.CategoryIconHelper
import com.hectorzaga.financeapp.ui.components.FinanceCard
import com.hectorzaga.financeapp.ui.components.StatusPill
import com.hectorzaga.financeapp.ui.settings.AppearanceSettingsView
import com.hectorzaga.financeapp.ui.settings.SettingsMenuCard
import com.hectorzaga.financeapp.ui.settings.SettingsSectionHeader
import com.hectorzaga.financeapp.ui.settings.SettingsTopBar
import com.hectorzaga.financeapp.ui.theme.FinanceTheme
import com.hectorzaga.financeapp.ui.theme.MonoSmall
import com.hectorzaga.financeapp.update.AppUpdateStatus
import com.hectorzaga.financeapp.update.AppUpdateUiState
import java.io.File

private enum class SettingsSection {
    MAIN,
    APPEARANCE,
    NOTIFICATIONS,
    CATEGORIES,
    PAYMENT_METHODS,
    PROFILE_BACKUP,
    REMOTE_SERVER
}

@Composable
fun SettingsScreen(
    uiState: FinanceAppUiState,
    onBack: () -> Unit,
    onUpdateThemePrefs: ((AppThemePreferences) -> AppThemePreferences) -> Unit,
    onUpdateNotificationPrefs: ((NotificationPreferences) -> NotificationPreferences) -> Unit,
    onSaveProfile: (name: String, avatarIconKey: String) -> Unit,
    onCreateCategory: (name: String, desc: String, iconKey: String, colorHex: String, type: TransactionType) -> Unit,
    onUpdateCategory: (id: String, name: String, desc: String, iconKey: String, colorHex: String) -> Unit,
    onToggleCategoryActive: (id: String, isActive: Boolean) -> Unit,
    onDeleteCategoryIfUnused: (id: String) -> Unit,
    onCreatePaymentMethod: (name: String, iconKey: String) -> Unit,
    onUpdatePaymentMethod: (id: String, name: String, iconKey: String) -> Unit,
    onTogglePaymentMethodActive: (id: String, isActive: Boolean) -> Unit,
    onDeletePaymentMethodIfUnused: (id: String) -> Unit,
    onSaveWorkerUrl: (String) -> Unit,
    onTestWorkerConnection: () -> Unit,
    onExportWorkspaceBackup: ((String, String) -> Unit) -> Unit,
    onImportWorkspaceBackupJson: (String) -> Unit,
    onExportAccountBackup: ((String, String) -> Unit) -> Unit,
    onImportAccountBackupJson: (String) -> Unit,
    onEmitMessage: (String) -> Unit,
    updateState: AppUpdateUiState = AppUpdateUiState(),
    onCheckUpdatesClick: () -> Unit = {},
    onOpenUpdateModalClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var currentSection by rememberSaveable { mutableStateOf(SettingsSection.MAIN) }
    val isAdmin = uiState.activeMember?.role?.canManageWorkspace == true

    BackHandler(enabled = true) {
        if (currentSection != SettingsSection.MAIN) {
            currentSection = SettingsSection.MAIN
        } else {
            onBack()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(FinanceTheme.colors.canvas)
    ) {
        AnimatedContent(
            targetState = currentSection,
            transitionSpec = {
                if (targetState != SettingsSection.MAIN) {
                    (fadeIn(tween(200)) + slideInHorizontally(tween(220)) { it / 6 }) togetherWith
                        (fadeOut(tween(150)) + slideOutHorizontally(tween(180)) { -it / 6 })
                } else {
                    (fadeIn(tween(200)) + slideInHorizontally(tween(220)) { -it / 6 }) togetherWith
                        (fadeOut(tween(150)) + slideOutHorizontally(tween(180)) { it / 6 })
                }
            },
            label = "FinanceSettingsSectionTransition"
        ) { targetSection ->
            when (targetSection) {
                SettingsSection.MAIN -> MainSettingsMenu(
                    uiState = uiState,
                    updateState = updateState,
                    onBackClick = onBack,
                    onNavigate = { currentSection = it },
                    onCheckUpdatesClick = onCheckUpdatesClick,
                    onOpenUpdateModalClick = onOpenUpdateModalClick
                )

                SettingsSection.APPEARANCE -> AppearanceSettingsView(
                    prefs = uiState.themePreferences,
                    onBackClick = { currentSection = SettingsSection.MAIN },
                    onUpdatePrefs = onUpdateThemePrefs
                )

                SettingsSection.NOTIFICATIONS -> NotificationsSettingsView(
                    prefs = uiState.notificationPreferences,
                    onBackClick = { currentSection = SettingsSection.MAIN },
                    onUpdatePrefs = onUpdateNotificationPrefs
                )

                SettingsSection.CATEGORIES -> CategoriesManagementView(
                    categories = uiState.categories,
                    isAdmin = isAdmin,
                    onBack = { currentSection = SettingsSection.MAIN },
                    onCreateCategory = onCreateCategory,
                    onUpdateCategory = onUpdateCategory,
                    onToggleCategoryActive = onToggleCategoryActive,
                    onDeleteCategoryIfUnused = onDeleteCategoryIfUnused
                )

                SettingsSection.PAYMENT_METHODS -> PaymentMethodsManagementView(
                    methods = uiState.paymentMethods,
                    isAdmin = isAdmin,
                    onBack = { currentSection = SettingsSection.MAIN },
                    onCreatePaymentMethod = onCreatePaymentMethod,
                    onUpdatePaymentMethod = onUpdatePaymentMethod,
                    onTogglePaymentMethodActive = onTogglePaymentMethodActive,
                    onDeletePaymentMethodIfUnused = onDeletePaymentMethodIfUnused
                )

                SettingsSection.PROFILE_BACKUP -> ProfileAndBackupView(
                    uiState = uiState,
                    onBackClick = { currentSection = SettingsSection.MAIN },
                    onSaveProfile = onSaveProfile,
                    onExportWorkspaceBackup = onExportWorkspaceBackup,
                    onImportWorkspaceBackupJson = onImportWorkspaceBackupJson,
                    onExportAccountBackup = onExportAccountBackup,
                    onImportAccountBackupJson = onImportAccountBackupJson,
                    onEmitMessage = onEmitMessage
                )

                SettingsSection.REMOTE_SERVER -> RemoteServerSettingsView(
                    uiState = uiState,
                    onBackClick = { currentSection = SettingsSection.MAIN },
                    onSaveWorkerUrl = onSaveWorkerUrl,
                    onTestWorkerConnection = onTestWorkerConnection
                )
            }
        }
    }
}

@Composable
private fun MainSettingsMenu(
    uiState: FinanceAppUiState,
    updateState: AppUpdateUiState,
    onBackClick: () -> Unit,
    onNavigate: (SettingsSection) -> Unit,
    onCheckUpdatesClick: () -> Unit,
    onOpenUpdateModalClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .navigationBarsPadding()
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SettingsTopBar(
                title = "Configuración",
                onBackClick = onBackClick
            )

            // 1. Apariencia (Clon exacto de NFC Bridge)
            SettingsMenuCard(
                icon = Icons.Rounded.Palette,
                title = "Apariencia",
                subtitle = "Tema, fondo OLED, color de acento, contraste automático e idioma",
                onClick = { onNavigate(SettingsSection.APPEARANCE) }
            )

            // 2. Notificaciones (avisos de gastos e ingresos fijos)
            val notifPrefs = uiState.notificationPreferences
            val notifSubtitle = if (!notifPrefs.enabled) {
                "Recordatorios pausados"
            } else {
                val expCount = notifPrefs.expenseReminders.count { it.enabled }
                val incCount = notifPrefs.incomeReminders.count { it.enabled }
                "Activas · $expCount aviso(s) de gastos · $incCount de ingresos"
            }
            SettingsMenuCard(
                icon = Icons.Rounded.Notifications,
                title = "Notificaciones",
                subtitle = notifSubtitle,
                onClick = { onNavigate(SettingsSection.NOTIFICATIONS) }
            )

            // 2. Categorías
            SettingsMenuCard(
                icon = Icons.Rounded.Category,
                title = "Categorías",
                subtitle = "${uiState.categories.count { it.isActive }} activas de ${uiState.categories.size} en ${uiState.activeWorkspace?.name ?: "espacio"}",
                onClick = { onNavigate(SettingsSection.CATEGORIES) }
            )

            // 3. Métodos de pago
            SettingsMenuCard(
                icon = Icons.Rounded.CreditCard,
                title = "Métodos de pago",
                subtitle = "${uiState.paymentMethods.count { it.isActive }} activos de ${uiState.paymentMethods.size}",
                onClick = { onNavigate(SettingsSection.PAYMENT_METHODS) }
            )

            // 4. Servidor remoto (Cloudflare Worker)
            SettingsMenuCard(
                icon = Icons.Rounded.CloudSync,
                title = "Servidor remoto",
                subtitle = uiState.workerBaseUrl,
                onClick = { onNavigate(SettingsSection.REMOTE_SERVER) }
            )

            // 5. Perfil y respaldo local
            SettingsMenuCard(
                icon = Icons.Rounded.Backup,
                title = "Perfil y respaldo",
                subtitle = "${uiState.localProfile.displayName} · Exportar e importar copia JSON",
                onClick = { onNavigate(SettingsSection.PROFILE_BACKUP) }
            )

            // 6. Actualizaciones vía GitHub (clon Cardeck)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsSectionHeader(title = "ACTUALIZACIONES (GITHUB)")

                Surface(
                    color = FinanceTheme.colors.surfaceCard,
                    contentColor = FinanceTheme.colors.textPrimary,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(
                        1.dp,
                        if (updateState.hasUpdateAvailable) FinanceTheme.colors.accentOutline
                        else FinanceTheme.colors.outlineGhost
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        val status = updateState.status
                        val statusDescription = when (status) {
                            is AppUpdateStatus.Idle -> "Versión instalada: v${BuildConfig.BASE_VERSION_NAME}"
                            is AppUpdateStatus.Checking -> "Buscando nuevas versiones en GitHub..."
                            is AppUpdateStatus.UpToDate -> "Estás al día (v${status.checkedVersion})"
                            is AppUpdateStatus.UpdateAvailable -> "Nueva versión v${status.release.version} disponible"
                            is AppUpdateStatus.Downloading -> "Descargando v${status.release.version} (${(status.progress * 100).toInt()}%)..."
                            is AppUpdateStatus.ReadyToInstall -> "v${status.release.version} lista para instalar"
                            is AppUpdateStatus.NoReleasesYet -> "Aún no hay releases publicados en GitHub"
                            is AppUpdateStatus.Error -> "Error al comprobar: ${status.message}"
                        }

                        if (updateState.hasUpdateAvailable && updateState.availableRelease != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onOpenUpdateModalClick)
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(FinanceTheme.colors.accentSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SystemUpdate,
                                        contentDescription = null,
                                        tint = FinanceTheme.colors.accentContent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Actualizar a v${updateState.availableRelease!!.version}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = FinanceTheme.colors.textPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = statusDescription,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = FinanceTheme.colors.accentContent,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            HorizontalDivider(color = FinanceTheme.colors.outlineGhost)
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = status !is AppUpdateStatus.Checking && status !is AppUpdateStatus.Downloading) {
                                    onCheckUpdatesClick()
                                }
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(FinanceTheme.colors.accentSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                if (status is AppUpdateStatus.Checking) {
                                    CircularProgressIndicator(
                                        color = FinanceTheme.colors.accentContent,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        tint = FinanceTheme.colors.accentContent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Buscar actualización",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = FinanceTheme.colors.textPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = statusDescription,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (updateState.hasUpdateAvailable) {
                                        FinanceTheme.colors.accentContent
                                    } else {
                                        FinanceTheme.colors.textMuted
                                    },
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Pie de página monoespaciado estilo NFC Bridge
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 28.dp, bottom = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            val shortId = uiState.localProfile.userId.take(8).ifBlank { "local" }
            Text(
                text = "FinanceApp · v${BuildConfig.BASE_VERSION_NAME} · ${BuildConfig.BUILD_ID} · ID $shortId",
                style = MonoSmall,
                color = FinanceTheme.colors.textMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ProfileAndBackupView(
    uiState: FinanceAppUiState,
    onBackClick: () -> Unit,
    onSaveProfile: (name: String, avatarIconKey: String) -> Unit,
    onExportWorkspaceBackup: ((String, String) -> Unit) -> Unit,
    onImportWorkspaceBackupJson: (String) -> Unit,
    onExportAccountBackup: ((String, String) -> Unit) -> Unit,
    onImportAccountBackupJson: (String) -> Unit,
    onEmitMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var nameInput by remember(uiState.localProfile.displayName) {
        mutableStateOf(uiState.localProfile.displayName)
    }
    var selectedIconKey by remember(uiState.localProfile.avatarIconKey) {
        mutableStateOf(uiState.localProfile.avatarIconKey)
    }
    var importTargetAccount by remember { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        }.onSuccess { text ->
            if (!text.isNullOrBlank()) {
                if (importTargetAccount) {
                    onImportAccountBackupJson(text)
                } else {
                    onImportWorkspaceBackupJson(text)
                }
            } else {
                onEmitMessage("El archivo seleccionado está vacío.")
            }
        }.onFailure { err ->
            onEmitMessage("No se pudo leer el archivo: ${err.message}")
        }
    }

    fun shareJsonBackup(fileName: String, subject: String, jsonText: String) {
        runCatching {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, fileName)
            file.writeText(jsonText, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, subject)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Guardar respaldo JSON").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }.onFailure { err ->
            onEmitMessage("Error al exportar respaldo: ${err.message}")
        }
    }

    val hasProfileChanges = nameInput.trim().isNotEmpty() && (
        nameInput.trim() != uiState.localProfile.displayName ||
            selectedIconKey != uiState.localProfile.avatarIconKey
        )
    val activeWorkspaceName = uiState.activeWorkspace?.name ?: "Espacio activo"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .navigationBarsPadding()
            .padding(bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        SettingsTopBar(title = "Perfil y respaldo", onBackClick = onBackClick)

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionHeader(title = "PERFIL LOCAL")
            Surface(
                color = FinanceTheme.colors.surfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, FinanceTheme.colors.outlineGhost),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(FinanceTheme.colors.accentSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = CategoryIconHelper.profileIconFor(selectedIconKey),
                                contentDescription = null,
                                tint = FinanceTheme.colors.accentContent,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tu identidad en este teléfono",
                                style = MaterialTheme.typography.titleSmall,
                                color = FinanceTheme.colors.textPrimary
                            )
                            Text(
                                text = "UUID: ${uiState.localProfile.userId.take(12)}…",
                                style = MonoSmall,
                                color = FinanceTheme.colors.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Text(
                        text = "Nombre visible",
                        style = MaterialTheme.typography.labelLarge,
                        color = FinanceTheme.colors.textMuted
                    )
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        singleLine = true,
                        shape = FinanceTheme.inputShape,
                        colors = FinanceTheme.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = "Ícono visible",
                        style = MaterialTheme.typography.labelLarge,
                        color = FinanceTheme.colors.textMuted
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CategoryIconHelper.profileIcons.forEach { (key, vector) ->
                            val isSelected = selectedIconKey == key
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) FinanceTheme.colors.accent
                                        else FinanceTheme.colors.surfaceElevated
                                    )
                                    .clickable { selectedIconKey = key },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = vector,
                                    contentDescription = key,
                                    tint = if (isSelected) FinanceTheme.colors.onAccent else FinanceTheme.colors.textMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = "Al guardar, tu nombre e ícono se sincronizan automáticamente en tus espacios compartidos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = FinanceTheme.colors.textMuted
                    )

                    Button(
                        onClick = { onSaveProfile(nameInput, selectedIconKey) },
                        enabled = hasProfileChanges,
                        colors = FinanceTheme.filledButtonColors(),
                        border = FinanceTheme.filledButtonBorder(),
                        shape = FinanceTheme.inputShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Guardar perfil", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionHeader(title = "RESPALDO DEL ESPACIO ACTIVO (JSON)")
            Surface(
                color = FinanceTheme.colors.surfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, FinanceTheme.colors.outlineGhost),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Respaldo local del espacio activo ($activeWorkspaceName)",
                        style = MaterialTheme.typography.titleSmall,
                        color = FinanceTheme.colors.textPrimary
                    )
                    Text(
                        text = "Exporta o restaura únicamente los movimientos, períodos, categorías y fijos de \"$activeWorkspaceName\" sin alterar tu perfil ni tus preferencias.",
                        style = MaterialTheme.typography.bodySmall,
                        color = FinanceTheme.colors.textMuted
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                onExportWorkspaceBackup { wsName, jsonText ->
                                    val safeName = wsName.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24)
                                    shareJsonBackup(
                                        fileName = "FinanceApp_Espacio_$safeName.json",
                                        subject = "Respaldo Espacio FinanceApp - $wsName",
                                        jsonText = jsonText
                                    )
                                }
                            },
                            colors = FinanceTheme.filledButtonColors(),
                            border = FinanceTheme.filledButtonBorder(),
                            shape = FinanceTheme.inputShape,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Exportar", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = {
                                importTargetAccount = false
                                importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            shape = FinanceTheme.inputShape,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Importar", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionHeader(title = "RESPALDO DE CUENTA COMPLETA (JSON)")
            Surface(
                color = FinanceTheme.colors.surfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, FinanceTheme.colors.outlineGhost),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Respaldo local de cuenta (${uiState.workspaces.size} espacio(s))",
                        style = MaterialTheme.typography.titleSmall,
                        color = FinanceTheme.colors.textPrimary
                    )
                    Text(
                        text = "Guarda o restaura tu perfil (nombre, ícono y UUID), tema, notificaciones y todos tus espacios sin duplicar tu usuario.",
                        style = MaterialTheme.typography.bodySmall,
                        color = FinanceTheme.colors.textMuted
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                onExportAccountBackup { label, jsonText ->
                                    val safeName = label.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24)
                                    shareJsonBackup(
                                        fileName = "FinanceApp_Cuenta_$safeName.json",
                                        subject = "Respaldo Completo Cuenta FinanceApp - $label",
                                        jsonText = jsonText
                                    )
                                }
                            },
                            colors = FinanceTheme.filledButtonColors(),
                            border = FinanceTheme.filledButtonBorder(),
                            shape = FinanceTheme.inputShape,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Exportar", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = {
                                importTargetAccount = true
                                importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            shape = FinanceTheme.inputShape,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Importar", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RemoteServerSettingsView(
    uiState: FinanceAppUiState,
    onBackClick: () -> Unit,
    onSaveWorkerUrl: (String) -> Unit,
    onTestWorkerConnection: () -> Unit
) {
    var workerUrlInput by remember(uiState.workerBaseUrl) {
        mutableStateOf(uiState.workerBaseUrl)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .navigationBarsPadding()
            .padding(bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        SettingsTopBar(title = "Servidor remoto", onBackClick = onBackClick)

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionHeader(title = "CLOUDFLARE WORKER")
            Surface(
                color = FinanceTheme.colors.surfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, FinanceTheme.colors.outlineGhost),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "URL del Worker de vinculación y sincronización",
                        style = MaterialTheme.typography.titleSmall,
                        color = FinanceTheme.colors.textPrimary
                    )
                    Text(
                        text = "Se usa para generar enlaces/QR de invitación y sincronizar espacios compartidos entre dispositivos Android.",
                        style = MaterialTheme.typography.bodySmall,
                        color = FinanceTheme.colors.textMuted
                    )
                    OutlinedTextField(
                        value = workerUrlInput,
                        onValueChange = { workerUrlInput = it },
                        singleLine = true,
                        shape = FinanceTheme.inputShape,
                        colors = FinanceTheme.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onSaveWorkerUrl(workerUrlInput) },
                            enabled = workerUrlInput.trim().isNotEmpty() && workerUrlInput.trim() != uiState.workerBaseUrl,
                            colors = FinanceTheme.filledButtonColors(),
                            border = FinanceTheme.filledButtonBorder(),
                            shape = FinanceTheme.inputShape,
                            modifier = Modifier.weight(1f)
                        ) { Text("Guardar URL") }
                        OutlinedButton(
                            onClick = onTestWorkerConnection,
                            enabled = !uiState.isSyncBusy,
                            shape = FinanceTheme.inputShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.CloudDone, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Probar")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoriesManagementView(
    categories: List<Category>,
    isAdmin: Boolean,
    onBack: () -> Unit,
    onCreateCategory: (name: String, desc: String, iconKey: String, colorHex: String, type: TransactionType) -> Unit,
    onUpdateCategory: (id: String, name: String, desc: String, iconKey: String, colorHex: String) -> Unit,
    onToggleCategoryActive: (id: String, isActive: Boolean) -> Unit,
    onDeleteCategoryIfUnused: (id: String) -> Unit
) {
    var selectedType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<Category?>(null) }

    val filtered = remember(categories, selectedType) {
        categories.filter { it.type == selectedType }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .navigationBarsPadding()
    ) {
        SettingsTopBar(
            title = "Categorías",
            onBackClick = onBack,
            trailingAction = if (isAdmin) {
                {
                    IconButton(onClick = { showCreateDialog = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Nueva categoría",
                            tint = FinanceTheme.colors.accentContent
                        )
                    }
                }
            } else null
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedType == TransactionType.EXPENSE,
                onClick = { selectedType = TransactionType.EXPENSE },
                label = { Text("Gastos (${categories.count { it.type == TransactionType.EXPENSE }})") }
            )
            FilterChip(
                selected = selectedType == TransactionType.INCOME,
                onClick = { selectedType = TransactionType.INCOME },
                label = { Text("Ingresos (${categories.count { it.type == TransactionType.INCOME }})") }
            )
        }

        if (!isAdmin) {
            Text(
                text = "Solo los Admins pueden crear, editar o desactivar categorías.",
                style = MaterialTheme.typography.labelMedium,
                color = FinanceTheme.colors.textMuted,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filtered, key = { it.id }) { cat ->
                val catColor = CategoryIconHelper.parseColor(cat.colorHex)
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
                                .background(catColor.copy(alpha = if (cat.isActive) 0.22f else 0.10f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = CategoryIconHelper.iconFor(cat.iconKey),
                                contentDescription = null,
                                tint = if (cat.isActive) catColor else FinanceTheme.colors.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (cat.isActive) FinanceTheme.colors.textPrimary else FinanceTheme.colors.textMuted
                                )
                                if (!cat.isActive) {
                                    StatusPill(
                                        text = "Inactiva",
                                        textColor = FinanceTheme.colors.textMuted,
                                        backgroundColor = FinanceTheme.colors.surfaceElevated
                                    )
                                }
                            }
                            if (cat.description.isNotBlank()) {
                                Text(
                                    text = cat.description,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = FinanceTheme.colors.textMuted
                                )
                            }
                        }

                        if (isAdmin) {
                            IconButton(
                                onClick = { editingCategory = cat },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Editar",
                                    tint = FinanceTheme.colors.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onDeleteCategoryIfUnused(cat.id) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Eliminar si no está en uso",
                                    tint = FinanceTheme.colors.negative,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Switch(
                                checked = cat.isActive,
                                onCheckedChange = { onToggleCategoryActive(cat.id, it) },
                                colors = FinanceTheme.switchColors()
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CategoryEditorDialog(
            initialCategory = null,
            type = selectedType,
            onDismiss = { showCreateDialog = false },
            onSave = { name, desc, iconKey, colorHex ->
                onCreateCategory(name, desc, iconKey, colorHex, selectedType)
                showCreateDialog = false
            }
        )
    }

    editingCategory?.let { cat ->
        CategoryEditorDialog(
            initialCategory = cat,
            type = cat.type,
            onDismiss = { editingCategory = null },
            onSave = { name, desc, iconKey, colorHex ->
                onUpdateCategory(cat.id, name, desc, iconKey, colorHex)
                editingCategory = null
            }
        )
    }
}

@Composable
private fun CategoryEditorDialog(
    initialCategory: Category?,
    type: TransactionType,
    onDismiss: () -> Unit,
    onSave: (name: String, desc: String, iconKey: String, colorHex: String) -> Unit
) {
    var name by remember { mutableStateOf(initialCategory?.name ?: "") }
    var description by remember { mutableStateOf(initialCategory?.description ?: "") }
    var selectedIcon by remember { mutableStateOf(initialCategory?.iconKey ?: "category") }
    var selectedColor by remember { mutableStateOf(initialCategory?.colorHex ?: "#3B82F6") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FinanceTheme.colors.surfaceCard,
        title = {
            Text(
                text = if (initialCategory == null) {
                    "Nueva categoría (${if (type == TransactionType.INCOME) "Ingreso" else "Gasto"})"
                } else {
                    "Editar categoría"
                },
                style = MaterialTheme.typography.titleLarge,
                color = FinanceTheme.colors.textPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre") },
                    singleLine = true,
                    shape = FinanceTheme.inputShape,
                    colors = FinanceTheme.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Descripción (opcional)") },
                    singleLine = true,
                    shape = FinanceTheme.inputShape,
                    colors = FinanceTheme.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Color",
                    style = MaterialTheme.typography.labelLarge,
                    color = FinanceTheme.colors.textMuted
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CategoryIconHelper.categoryColors.forEach { hex ->
                        val c = CategoryIconHelper.parseColor(hex)
                        val isSelected = selectedColor.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(c)
                                .then(
                                    if (isSelected) Modifier.border(2.dp, FinanceTheme.colors.textPrimary, CircleShape)
                                    else Modifier
                                )
                                .clickable { selectedColor = hex }
                        )
                    }
                }

                Text(
                    text = "Ícono",
                    style = MaterialTheme.typography.labelLarge,
                    color = FinanceTheme.colors.textMuted
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val activeColor = CategoryIconHelper.parseColor(selectedColor)
                    CategoryIconHelper.categoryIcons.forEach { (key, vector) ->
                        val isSelected = selectedIcon == key
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) activeColor.copy(alpha = 0.25f)
                                    else FinanceTheme.colors.surfaceElevated
                                )
                                .clickable { selectedIcon = key },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = vector,
                                contentDescription = key,
                                tint = if (isSelected) activeColor else FinanceTheme.colors.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim(), description.trim(), selectedIcon, selectedColor) },
                enabled = name.trim().isNotEmpty(),
                colors = FinanceTheme.filledButtonColors(),
                border = FinanceTheme.filledButtonBorder(),
                shape = FinanceTheme.inputShape
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, shape = FinanceTheme.inputShape) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun PaymentMethodsManagementView(
    methods: List<PaymentMethod>,
    isAdmin: Boolean,
    onBack: () -> Unit,
    onCreatePaymentMethod: (name: String, iconKey: String) -> Unit,
    onUpdatePaymentMethod: (id: String, name: String, iconKey: String) -> Unit,
    onTogglePaymentMethodActive: (id: String, isActive: Boolean) -> Unit,
    onDeletePaymentMethodIfUnused: (id: String) -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingMethod by remember { mutableStateOf<PaymentMethod?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .navigationBarsPadding()
    ) {
        SettingsTopBar(
            title = "Métodos de pago",
            onBackClick = onBack,
            trailingAction = if (isAdmin) {
                {
                    IconButton(onClick = { showCreateDialog = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Nuevo método",
                            tint = FinanceTheme.colors.accentContent
                        )
                    }
                }
            } else null
        )

        if (!isAdmin) {
            Text(
                text = "Solo los Admins pueden gestionar métodos de pago.",
                style = MaterialTheme.typography.labelMedium,
                color = FinanceTheme.colors.textMuted,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(methods, key = { it.id }) { pm ->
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
                                .background(FinanceTheme.colors.surfaceElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = CategoryIconHelper.iconFor(pm.iconKey),
                                contentDescription = null,
                                tint = if (pm.isActive) FinanceTheme.colors.accentContent else FinanceTheme.colors.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pm.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (pm.isActive) FinanceTheme.colors.textPrimary else FinanceTheme.colors.textMuted
                            )
                            if (!pm.isActive) {
                                Text(
                                    text = "Inactivo",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = FinanceTheme.colors.textMuted
                                )
                            }
                        }

                        if (isAdmin) {
                            IconButton(
                                onClick = { editingMethod = pm },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Editar",
                                    tint = FinanceTheme.colors.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onDeletePaymentMethodIfUnused(pm.id) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Eliminar si no está en uso",
                                    tint = FinanceTheme.colors.negative,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Switch(
                                checked = pm.isActive,
                                onCheckedChange = { onTogglePaymentMethodActive(pm.id, it) },
                                colors = FinanceTheme.switchColors()
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        PaymentMethodEditorDialog(
            initialMethod = null,
            onDismiss = { showCreateDialog = false },
            onSave = { name, iconKey ->
                onCreatePaymentMethod(name, iconKey)
                showCreateDialog = false
            }
        )
    }

    editingMethod?.let { pm ->
        PaymentMethodEditorDialog(
            initialMethod = pm,
            onDismiss = { editingMethod = null },
            onSave = { name, iconKey ->
                onUpdatePaymentMethod(pm.id, name, iconKey)
                editingMethod = null
            }
        )
    }
}

@Composable
private fun PaymentMethodEditorDialog(
    initialMethod: PaymentMethod?,
    onDismiss: () -> Unit,
    onSave: (name: String, iconKey: String) -> Unit
) {
    var name by remember { mutableStateOf(initialMethod?.name ?: "") }
    var selectedIcon by remember { mutableStateOf(initialMethod?.iconKey ?: "payments") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FinanceTheme.colors.surfaceCard,
        title = {
            Text(
                text = if (initialMethod == null) "Nuevo método de pago" else "Editar método de pago",
                style = MaterialTheme.typography.titleLarge,
                color = FinanceTheme.colors.textPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre (ej. BCP, Yape, Efectivo)") },
                    singleLine = true,
                    shape = FinanceTheme.inputShape,
                    colors = FinanceTheme.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Ícono",
                    style = MaterialTheme.typography.labelLarge,
                    color = FinanceTheme.colors.textMuted
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CategoryIconHelper.paymentMethodIcons.forEach { (key, vector) ->
                        val isSelected = selectedIcon == key
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) FinanceTheme.colors.accentSoft
                                    else FinanceTheme.colors.surfaceElevated
                                )
                                .clickable { selectedIcon = key },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = vector,
                                contentDescription = key,
                                tint = if (isSelected) FinanceTheme.colors.accentContent else FinanceTheme.colors.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim(), selectedIcon) },
                enabled = name.trim().isNotEmpty(),
                colors = FinanceTheme.filledButtonColors(),
                border = FinanceTheme.filledButtonBorder(),
                shape = FinanceTheme.inputShape
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, shape = FinanceTheme.inputShape) {
                Text("Cancelar")
            }
        }
    )
}
