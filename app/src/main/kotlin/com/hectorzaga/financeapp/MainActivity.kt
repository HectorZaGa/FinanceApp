package com.hectorzaga.financeapp

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.LocaleList
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hectorzaga.financeapp.data.remote.WorkerSyncClient
import com.hectorzaga.financeapp.domain.model.CurrencyCode
import com.hectorzaga.financeapp.domain.model.ThemeMode
import com.hectorzaga.financeapp.domain.model.WorkspaceRole
import com.hectorzaga.financeapp.notifications.RecurringReminderScheduler
import com.hectorzaga.financeapp.ui.FinanceAppUiState
import com.hectorzaga.financeapp.ui.FinanceAppViewModel
import com.hectorzaga.financeapp.ui.components.FinanceSlidingNavigationBar
import com.hectorzaga.financeapp.ui.components.NavTabItem
import com.hectorzaga.financeapp.ui.components.StatusPill
import com.hectorzaga.financeapp.ui.components.UpdateAvailableDialog
import com.hectorzaga.financeapp.ui.screens.DashboardScreen
import com.hectorzaga.financeapp.ui.screens.MovementFilterTab
import com.hectorzaga.financeapp.ui.screens.MovementsScreen
import com.hectorzaga.financeapp.ui.screens.RecurringScreen
import com.hectorzaga.financeapp.ui.screens.SettingsScreen
import com.hectorzaga.financeapp.ui.screens.SpacesScreen
import com.hectorzaga.financeapp.ui.screens.StatsScreen
import com.hectorzaga.financeapp.ui.settings.AppLocaleHelper
import com.hectorzaga.financeapp.ui.settings.ParallaxSettingsHost
import com.hectorzaga.financeapp.ui.theme.AccentContrastUtils
import com.hectorzaga.financeapp.ui.theme.FinanceAppTheme
import com.hectorzaga.financeapp.ui.theme.FinanceTheme
import com.hectorzaga.financeapp.update.AppUpdateManager
import com.hectorzaga.financeapp.update.AppUpdateStatus
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs

private enum class MainTab(
    val label: String,
    val icon: ImageVector
) {
    STATS("Estadíst.", Icons.Rounded.BarChart),
    RECURRING("Fijos", Icons.Rounded.CalendarMonth),
    DASHBOARD("Resumen", Icons.Rounded.Dashboard),
    MOVEMENTS("Movim.", Icons.Rounded.SwapHoriz),
    SPACES("Espacios", Icons.Rounded.Groups)
}

private data class DirectTabJump(val fromPage: Int, val toPage: Int)

class MainActivity : ComponentActivity() {

    private var pendingDeepLinkCode by mutableStateOf<String?>(null)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            RecurringReminderScheduler.triggerImmediateCheck(applicationContext)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppLocaleHelper.captureSystemLocaleFromConfiguration(resources.configuration)
        enableEdgeToEdge()
        consumeInviteIntent(intent)
        requestNotificationsIfNeeded()

        val app = application as FinanceApplication

        setContent {
            val viewModel: FinanceAppViewModel = viewModel(
                factory = FinanceAppViewModel.factory(
                    repository = app.repository,
                    preferences = app.preferences,
                    syncClient = app.syncClient,
                    onScheduleReminders = {
                        RecurringReminderScheduler.triggerImmediateCheck(applicationContext)
                    }
                )
            )
            val uiState by viewModel.uiState.collectAsState()
            val lifecycleOwner = LocalLifecycleOwner.current

            DisposableEffect(lifecycleOwner, viewModel) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_START -> viewModel.setAppForeground(true)
                        Lifecycle.Event.ON_STOP -> viewModel.setAppForeground(false)
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            LaunchedEffect(pendingDeepLinkCode) {
                val code = pendingDeepLinkCode ?: return@LaunchedEffect
                pendingDeepLinkCode = null
                viewModel.resolveRemoteInvite(code)
            }

            val prefs = uiState.themePreferences
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (prefs.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> systemDark
            }
            val customAccent = remember(prefs.accentHex) {
                AccentContrastUtils.parseHexOrDefault(prefs.accentHex)
            }

            // Aplicar idioma seleccionado (Sistema / Español / English) igual que NFC Bridge
            val baseContext = LocalContext.current
            val baseConfig = LocalConfiguration.current
            val localizedContext = remember(prefs.language, baseContext, baseConfig) {
                val targetLocale = AppLocaleHelper.resolveLocale(prefs.language, baseContext.applicationContext)
                val cfg = Configuration(baseConfig).apply {
                    setLocale(targetLocale)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        setLocales(LocaleList(targetLocale))
                    }
                }
                baseContext.createConfigurationContext(cfg)
            }
            val localizedConfig = remember(localizedContext) { localizedContext.resources.configuration }

            CompositionLocalProvider(
                LocalConfiguration provides localizedConfig,
                LocalContext provides localizedContext,
                LocalActivityResultRegistryOwner provides this@MainActivity,
                LocalOnBackPressedDispatcherOwner provides this@MainActivity
            ) {
                FinanceAppTheme(
                    customAccent = customAccent,
                    darkTheme = darkTheme,
                    dynamicColor = prefs.dynamicColors,
                    pureBlackBackground = prefs.pureBlackBackground,
                    adaptiveContrast = prefs.adaptiveAccentContrast
                ) {
                    FinanceAppRoot(
                        uiState = uiState,
                        viewModel = viewModel,
                        onExitApp = { finish() }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeInviteIntent(intent)
    }

    private fun consumeInviteIntent(intent: Intent?) {
        val dataString = intent?.dataString ?: return
        val extracted = WorkerSyncClient.extractInviteCode(dataString) ?: return
        pendingDeepLinkCode = extracted
    }

    private fun requestNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                RecurringReminderScheduler.triggerImmediateCheck(applicationContext)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FinanceAppRoot(
    uiState: FinanceAppUiState,
    viewModel: FinanceAppViewModel,
    onExitApp: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val updateState by AppUpdateManager.state.collectAsState()
    val transactionDraft by viewModel.transactionDraft.collectAsState()
    val recurringDraft by viewModel.recurringDraft.collectAsState()
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(MainTab.DASHBOARD.ordinal) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showWorkspaceSheet by remember { mutableStateOf(false) }
    var showCreateWorkspaceDialog by remember { mutableStateOf(false) }
    var movementsFilterRequest by remember { mutableStateOf<Pair<MovementFilterTab, Int>?>(null) }
    var movementsFilterSeq by remember { mutableIntStateOf(0) }
    var lastBackPressTime by remember { mutableLongStateOf(0L) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.messages.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(Unit) {
        AppUpdateManager.checkForUpdatesOnStartup(context, BuildConfig.BASE_VERSION_NAME)
    }

    BackHandler(enabled = !showSettings) {
        val now = System.currentTimeMillis()
        if (now - lastBackPressTime < 2000L) {
            onExitApp()
        } else {
            lastBackPressTime = now
            Toast.makeText(context, "Presiona atrás de nuevo para salir", Toast.LENGTH_SHORT).show()
        }
    }

    ParallaxSettingsHost(
        showSettings = showSettings,
        mainContent = {
            val pagerState = rememberPagerState(
                initialPage = selectedTabIndex,
                pageCount = { MainTab.entries.size }
            )
            var pendingTargetPage by remember { mutableStateOf<Int?>(null) }
            var directJump by remember { mutableStateOf<DirectTabJump?>(null) }
            val directJumpProgress = remember { Animatable(0f) }

            LaunchedEffect(pagerState) {
                snapshotFlow { pagerState.settledPage to pagerState.isScrollInProgress }
                    .distinctUntilChanged()
                    .collect { (settled, scrolling) ->
                        if (!scrolling && pendingTargetPage == null && directJump == null && selectedTabIndex != settled) {
                            selectedTabIndex = settled
                        }
                    }
            }

            LaunchedEffect(selectedTabIndex) {
                val targetPage = selectedTabIndex
                val startPage = pagerState.currentPage
                if (startPage != targetPage || pagerState.currentPageOffsetFraction != 0f) {
                    pendingTargetPage = targetPage
                    try {
                        if (abs(targetPage - startPage) >= 2 && directJump == null) {
                            directJump = DirectTabJump(startPage, targetPage)
                            directJumpProgress.snapTo(0f)
                            pagerState.scrollToPage(targetPage)
                            directJumpProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
                            )
                        } else {
                            directJump = null
                            pagerState.animateScrollToPage(
                                page = targetPage,
                                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
                            )
                        }
                    } finally {
                        if (pendingTargetPage == targetPage) {
                            pendingTargetPage = null
                            directJump = null
                        }
                    }
                }
            }

            val navOffsetProvider: () -> Float = {
                directJump?.let { jump ->
                    jump.fromPage + (jump.toPage - jump.fromPage) * directJumpProgress.value
                } ?: (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                    .coerceIn(0f, (MainTab.entries.size - 1).toFloat())
            }

            val navItems = remember {
                MainTab.entries.map { NavTabItem(label = it.label, icon = it.icon) }
            }

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = FinanceTheme.colors.canvas,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    FinanceTopBar(
                        uiState = uiState,
                        onOpenWorkspacePicker = { showWorkspaceSheet = true },
                        onQuickSync = viewModel::syncActiveWorkspace,
                        onOpenSettings = { showSettings = true }
                    )
                },
                bottomBar = {
                    FinanceSlidingNavigationBar(
                        tabs = navItems,
                        animatedPageOffsetProvider = navOffsetProvider,
                        onTabSelected = { selectedTabIndex = it }
                    )
                }
            ) { innerPadding ->
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) { page ->
                    when (MainTab.entries[page]) {
                        MainTab.DASHBOARD -> DashboardScreen(
                            uiState = uiState,
                            onEnsureMonth = viewModel::ensureRecurringOccurrencesForMonth,
                            onCreatePeriod = viewModel::createPeriod,
                            onOpenMovements = { targetFilter ->
                                movementsFilterSeq += 1
                                movementsFilterRequest = targetFilter to movementsFilterSeq
                                selectedTabIndex = MainTab.MOVEMENTS.ordinal
                            },
                            onOpenRecurring = { selectedTabIndex = MainTab.RECURRING.ordinal }
                        )
                        MainTab.MOVEMENTS -> MovementsScreen(
                            uiState = uiState,
                            onCreateTransaction = viewModel::createTransaction,
                            onUpdateTransaction = viewModel::updateTransaction,
                            onDeleteTransaction = viewModel::deleteTransaction,
                            onReviewTransaction = viewModel::reviewTransaction,
                            onRecordOccurrencePayment = viewModel::recordOccurrencePayment,
                            requestedFilter = movementsFilterRequest,
                            createDraft = transactionDraft,
                            onSaveCreateDraft = viewModel::saveTransactionDraft
                        )
                        MainTab.RECURRING -> RecurringScreen(
                            uiState = uiState,
                            onEnsureMonth = viewModel::ensureRecurringOccurrencesForMonth,
                            onCreatePeriod = viewModel::createPeriod,
                            onCreateTemplate = viewModel::createRecurringTemplate,
                            onUpdateTemplate = viewModel::updateRecurringTemplate,
                            onToggleTemplateActive = viewModel::toggleRecurringTemplateActive,
                            onRecordPayment = viewModel::recordOccurrencePayment,
                            onSetOccurrenceCancelled = viewModel::setOccurrenceCancelled,
                            onVoidPayment = viewModel::voidOccurrencePayment,
                            createDraft = recurringDraft,
                            onSaveCreateDraft = viewModel::saveRecurringDraft
                        )
                        MainTab.STATS -> StatsScreen(
                            uiState = uiState,
                            onCreatePeriod = viewModel::createPeriod,
                            onExportMessage = viewModel::emitMessage
                        )
                        MainTab.SPACES -> SpacesScreen(
                            uiState = uiState,
                            onSelectWorkspace = viewModel::selectWorkspace,
                            onOpenCreateWorkspace = { showCreateWorkspaceDialog = true },
                            onRenameWorkspace = viewModel::renameActiveWorkspace,
                            onRenameMember = viewModel::renameMember,
                            onUpdateMemberRole = viewModel::updateMemberRole,
                            onRemoveMember = viewModel::removeMember,
                            onSwitchActiveActor = viewModel::switchActiveActor,
                            onCreateRemoteInvite = viewModel::createRemoteInvite,
                            onDismissInviteLink = viewModel::dismissInviteLink,
                            onResolveRemoteInvite = viewModel::resolveRemoteInvite,
                            onSyncActiveWorkspace = viewModel::syncActiveWorkspace,
                            onEmitMessage = viewModel::emitMessage
                        )
                    }
                }
            }
        },
        settingsContent = {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = FinanceTheme.colors.canvas,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
            ) { padding ->
                SettingsScreen(
                    uiState = uiState,
                    onBack = { showSettings = false },
                    onUpdateThemePrefs = viewModel::updateThemePreferences,
                    onUpdateNotificationPrefs = viewModel::updateNotificationPreferences,
                    onSaveProfileName = viewModel::updateProfileName,
                    onCreateCategory = viewModel::createCategory,
                    onUpdateCategory = viewModel::updateCategory,
                    onToggleCategoryActive = viewModel::toggleCategoryActive,
                    onDeleteCategoryIfUnused = viewModel::deleteCategoryIfUnused,
                    onCreatePaymentMethod = viewModel::createPaymentMethod,
                    onUpdatePaymentMethod = viewModel::updatePaymentMethod,
                    onTogglePaymentMethodActive = viewModel::togglePaymentMethodActive,
                    onDeletePaymentMethodIfUnused = viewModel::deletePaymentMethodIfUnused,
                    onSaveWorkerUrl = viewModel::updateWorkerBaseUrl,
                    onTestWorkerConnection = viewModel::testWorkerConnection,
                    onExportBackup = viewModel::exportActiveWorkspaceBackup,
                    onImportBackupJson = viewModel::importWorkspaceBackupJson,
                    onEmitMessage = viewModel::emitMessage,
                    updateState = updateState,
                    onCheckUpdatesClick = {
                        scope.launch {
                            val res = AppUpdateManager.checkForUpdates(
                                context = context,
                                currentVersion = BuildConfig.BASE_VERSION_NAME,
                                openModalIfFound = true
                            )
                            when (res) {
                                is AppUpdateStatus.UpToDate ->
                                    viewModel.emitMessage("Ya tienes la última versión (v${res.checkedVersion})")
                                is AppUpdateStatus.NoReleasesYet ->
                                    viewModel.emitMessage("Aún no hay releases publicados en GitHub")
                                is AppUpdateStatus.Error ->
                                    viewModel.emitMessage("Error al buscar actualizaciones: ${res.message}")
                                else -> Unit
                            }
                        }
                    },
                    onOpenUpdateModalClick = {
                        AppUpdateManager.openUpdateModal()
                    },
                    modifier = Modifier.padding(padding)
                )
            }
        }
    )

    if (updateState.showModal && updateState.hasUpdateAvailable) {
        UpdateAvailableDialog(
            updateState = updateState,
            onStartUpdate = { release ->
                scope.launch { AppUpdateManager.downloadAndInstall(context, release) }
            },
            onInstallReadyApk = {
                val ready = updateState.status as? AppUpdateStatus.ReadyToInstall
                if (ready != null) {
                    AppUpdateManager.launchApkInstaller(context, ready.apkFile)
                }
            },
            onOpenInstallPermission = {
                AppUpdateManager.clearInstallPermissionPrompt()
                AppUpdateManager.openInstallUnknownAppsSettings(context)
            },
            onRemindLater = { AppUpdateManager.dismissModalRemindLater() }
        )
    }

    if (showWorkspaceSheet) {
        val workspaceSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showWorkspaceSheet = false },
            sheetState = workspaceSheetState,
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
                Text(
                    text = "Cambiar espacio financiero",
                    style = MaterialTheme.typography.titleLarge,
                    color = FinanceTheme.colors.textPrimary
                )
                uiState.workspaces.forEach { ws ->
                    val active = ws.id == uiState.activeWorkspace?.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (active) FinanceTheme.colors.accentSoft
                                else FinanceTheme.colors.surfaceElevated
                            )
                            .clickable {
                                viewModel.selectWorkspace(ws.id)
                                showWorkspaceSheet = false
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = ws.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = FinanceTheme.colors.textPrimary
                            )
                            Text(
                                text = ws.currency.displayName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = FinanceTheme.colors.textMuted
                            )
                        }
                        if (active) {
                            StatusPill(
                                text = "Activo",
                                textColor = FinanceTheme.colors.accentContent,
                                backgroundColor = FinanceTheme.colors.surfaceCard
                            )
                        }
                    }
                }
                Button(
                    onClick = {
                        showWorkspaceSheet = false
                        showCreateWorkspaceDialog = true
                    },
                    colors = FinanceTheme.filledButtonColors(),
                    border = FinanceTheme.filledButtonBorder(),
                    shape = FinanceTheme.inputShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Crear nuevo espacio")
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showCreateWorkspaceDialog) {
        CreateWorkspaceDialog(
            onDismiss = { showCreateWorkspaceDialog = false },
            onConfirm = { name, currency, isShared ->
                viewModel.createWorkspace(name, currency, isShared)
                showCreateWorkspaceDialog = false
            }
        )
    }

    uiState.pendingInvitePreview?.let { preview ->
        val roleDesc = when (preview.assignedRole) {
            WorkspaceRole.ADMIN -> "Admin (control total y aprobaciones)"
            WorkspaceRole.EDITOR -> "Editor (requiere aprobación de Admin)"
            WorkspaceRole.VIEWER -> "Lector (solo consulta)"
        }
        AlertDialog(
            onDismissRequest = viewModel::dismissPendingInvite,
            containerColor = FinanceTheme.colors.surfaceCard,
            title = {
                Text(
                    text = "Unirse a \"${preview.workspaceName}\"",
                    style = MaterialTheme.typography.titleLarge,
                    color = FinanceTheme.colors.textPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Invitado por: ${preview.hostDisplayName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FinanceTheme.colors.textPrimary
                    )
                    Text(
                        text = "Moneda fija: ${preview.currency.displayName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FinanceTheme.colors.textMuted
                    )
                    Text(
                        text = "Rol asignado: $roleDesc",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FinanceTheme.colors.accentContent
                    )
                    Text(
                        text = "Código de sala: ${preview.code}",
                        style = MaterialTheme.typography.labelMedium,
                        color = FinanceTheme.colors.textMuted
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.confirmJoinPendingInvite()
                        selectedTabIndex = MainTab.DASHBOARD.ordinal
                    },
                    colors = FinanceTheme.filledButtonColors(),
                    border = FinanceTheme.filledButtonBorder(),
                    shape = FinanceTheme.inputShape
                ) { Text("Unirme al espacio") }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = viewModel::dismissPendingInvite,
                    shape = FinanceTheme.inputShape
                ) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun FinanceTopBar(
    uiState: FinanceAppUiState,
    onOpenWorkspacePicker: () -> Unit,
    onQuickSync: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val isLinkedRemote = !uiState.activeWorkspace?.inviteCode.isNullOrBlank()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(FinanceTheme.colors.surfaceCard)
                .clickable(onClick = onOpenWorkspacePicker)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column {
                Text(
                    text = uiState.activeWorkspace?.name ?: "FinanceApp",
                    style = MaterialTheme.typography.titleMedium,
                    color = FinanceTheme.colors.textPrimary
                )
                val roleText = when (uiState.activeMember?.role) {
                    WorkspaceRole.ADMIN -> "Admin"
                    WorkspaceRole.EDITOR -> "Editor"
                    WorkspaceRole.VIEWER -> "Lector"
                    null -> ""
                }
                val currencySymbol = uiState.activeWorkspace?.currency?.symbol ?: ""
                if (roleText.isNotEmpty()) {
                    Text(
                        text = "$currencySymbol · $roleText (${uiState.activeMember?.displayName.orEmpty()})",
                        style = MaterialTheme.typography.labelMedium,
                        color = FinanceTheme.colors.textMuted
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Cambiar espacio",
                tint = FinanceTheme.colors.textMuted,
                modifier = Modifier.size(20.dp)
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isLinkedRemote) {
                IconButton(
                    onClick = onQuickSync,
                    enabled = !uiState.isSyncBusy,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(FinanceTheme.colors.surfaceCard)
                ) {
                    if (uiState.isSyncBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = FinanceTheme.colors.accentContent
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = "Sincronizar espacio",
                            tint = FinanceTheme.colors.accentContent,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }

            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(FinanceTheme.colors.surfaceCard)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Configuración",
                    tint = FinanceTheme.colors.textPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun CreateWorkspaceDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, CurrencyCode, Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedCurrency by remember { mutableStateOf(CurrencyCode.PEN) }
    var isShared by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FinanceTheme.colors.surfaceCard,
        title = {
            Text(
                text = "Nuevo espacio financiero",
                style = MaterialTheme.typography.titleLarge,
                color = FinanceTheme.colors.textPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre (ej. Hogar, Negocio)") },
                    singleLine = true,
                    shape = FinanceTheme.inputShape,
                    colors = FinanceTheme.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Moneda fija del espacio",
                    style = MaterialTheme.typography.labelLarge,
                    color = FinanceTheme.colors.textMuted
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(CurrencyCode.PEN, CurrencyCode.USD, CurrencyCode.EUR).forEach { code ->
                        FilterChip(
                            selected = selectedCurrency == code,
                            onClick = { selectedCurrency = code },
                            label = { Text("${code.symbol} ${code.name}") }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Espacio compartido",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FinanceTheme.colors.textPrimary
                    )
                    Switch(
                        checked = isShared,
                        onCheckedChange = { isShared = it },
                        colors = FinanceTheme.switchColors()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, selectedCurrency, isShared) },
                enabled = name.trim().isNotEmpty(),
                colors = FinanceTheme.filledButtonColors(),
                border = FinanceTheme.filledButtonBorder(),
                shape = FinanceTheme.inputShape
            ) {
                Text("Crear")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = FinanceTheme.inputShape
            ) {
                Text("Cancelar")
            }
        }
    )
}
