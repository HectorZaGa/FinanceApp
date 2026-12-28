package com.hectorzaga.financeapp.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.hectorzaga.financeapp.domain.model.Category
import com.hectorzaga.financeapp.domain.model.PaymentMethod
import com.hectorzaga.financeapp.domain.model.ThemeMode
import com.hectorzaga.financeapp.domain.model.TransactionType
import com.hectorzaga.financeapp.ui.FinanceAppUiState
import com.hectorzaga.financeapp.ui.components.CategoryIconHelper
import com.hectorzaga.financeapp.ui.components.FinanceCard
import com.hectorzaga.financeapp.ui.components.SectionLabel
import com.hectorzaga.financeapp.ui.components.StatusPill
import com.hectorzaga.financeapp.ui.theme.FinanceTheme
import java.io.File

private enum class SettingsSection {
    ROOT,
    CATEGORIES,
    PAYMENT_METHODS
}

@Composable
fun SettingsScreen(
    uiState: FinanceAppUiState,
    onBack: () -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSaveProfileName: (String) -> Unit,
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
    onExportBackup: ((String, String) -> Unit) -> Unit,
    onImportBackupJson: (String) -> Unit,
    onEmitMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSection by remember { mutableStateOf(SettingsSection.ROOT) }
    val isAdmin = uiState.activeMember?.role?.canManageWorkspace == true

    BackHandler(enabled = activeSection != SettingsSection.ROOT) {
        activeSection = SettingsSection.ROOT
    }

    when (activeSection) {
        SettingsSection.ROOT -> SettingsRootView(
            uiState = uiState,
            onBack = onBack,
            onSelectThemeMode = onSelectThemeMode,
            onSaveProfileName = onSaveProfileName,
            onOpenCategories = { activeSection = SettingsSection.CATEGORIES },
            onOpenPaymentMethods = { activeSection = SettingsSection.PAYMENT_METHODS },
            onSaveWorkerUrl = onSaveWorkerUrl,
            onTestWorkerConnection = onTestWorkerConnection,
            onExportBackup = onExportBackup,
            onImportBackupJson = onImportBackupJson,
            onEmitMessage = onEmitMessage,
            modifier = modifier
        )

        SettingsSection.CATEGORIES -> CategoriesManagementView(
            categories = uiState.categories,
            isAdmin = isAdmin,
            onBack = { activeSection = SettingsSection.ROOT },
            onCreateCategory = onCreateCategory,
            onUpdateCategory = onUpdateCategory,
            onToggleCategoryActive = onToggleCategoryActive,
            onDeleteCategoryIfUnused = onDeleteCategoryIfUnused,
            modifier = modifier
        )

        SettingsSection.PAYMENT_METHODS -> PaymentMethodsManagementView(
            methods = uiState.paymentMethods,
            isAdmin = isAdmin,
            onBack = { activeSection = SettingsSection.ROOT },
            onCreatePaymentMethod = onCreatePaymentMethod,
            onUpdatePaymentMethod = onUpdatePaymentMethod,
            onTogglePaymentMethodActive = onTogglePaymentMethodActive,
            onDeletePaymentMethodIfUnused = onDeletePaymentMethodIfUnused,
            modifier = modifier
        )
    }
}

@Composable
private fun SettingsRootView(
    uiState: FinanceAppUiState,
    onBack: () -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSaveProfileName: (String) -> Unit,
    onOpenCategories: () -> Unit,
    onOpenPaymentMethods: () -> Unit,
    onSaveWorkerUrl: (String) -> Unit,
    onTestWorkerConnection: () -> Unit,
    onExportBackup: ((String, String) -> Unit) -> Unit,
    onImportBackupJson: (String) -> Unit,
    onEmitMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var nameInput by remember(uiState.localProfile.displayName) {
        mutableStateOf(uiState.localProfile.displayName)
    }
    var workerUrlInput by remember(uiState.workerBaseUrl) {
        mutableStateOf(uiState.workerBaseUrl)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        }.onSuccess { text ->
            if (!text.isNullOrBlank()) {
                onImportBackupJson(text)
            } else {
                onEmitMessage("El archivo seleccionado está vacío.")
            }
        }.onFailure { err ->
            onEmitMessage("No se pudo leer el archivo: ${err.message}")
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        SettingsHeader(title = "Configuración", onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                SectionLabel(text = "CATÁLOGOS DEL ESPACIO")
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsMenuRow(
                        icon = Icons.Rounded.Category,
                        title = "Categorías",
                        subtitle = "${uiState.categories.count { it.isActive }} activas de ${uiState.categories.size} en ${uiState.activeWorkspace?.name ?: "espacio"}",
                        onClick = onOpenCategories
                    )
                    SettingsMenuRow(
                        icon = Icons.Rounded.CreditCard,
                        title = "Métodos de pago",
                        subtitle = "${uiState.paymentMethods.count { it.isActive }} activos de ${uiState.paymentMethods.size}",
                        onClick = onOpenPaymentMethods
                    )
                }
            }

            item {
                SectionLabel(text = "APARIENCIA")
                Spacer(modifier = Modifier.height(6.dp))
                FinanceCard {
                    Text(
                        text = "Tema visual",
                        style = MaterialTheme.typography.titleMedium,
                        color = FinanceTheme.colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Heredado de NFC Bridge con soporte Oscuro, OLED puro y Claro.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FinanceTheme.colors.textMuted
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            ThemeMode.DARK to "Oscuro",
                            ThemeMode.OLED to "OLED",
                            ThemeMode.LIGHT to "Claro",
                            ThemeMode.SYSTEM to "Sistema"
                        ).forEach { (mode, label) ->
                            FilterChip(
                                selected = uiState.themePreferences.themeMode == mode,
                                onClick = { onSelectThemeMode(mode) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }

            item {
                SectionLabel(text = "PERFIL LOCAL")
                Spacer(modifier = Modifier.height(6.dp))
                FinanceCard {
                    Text(
                        text = "Nombre en este dispositivo",
                        style = MaterialTheme.typography.titleMedium,
                        color = FinanceTheme.colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        singleLine = true,
                        shape = FinanceTheme.inputShape,
                        colors = FinanceTheme.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { onSaveProfileName(nameInput) },
                        enabled = nameInput.trim().isNotEmpty() && nameInput.trim() != uiState.localProfile.displayName,
                        colors = FinanceTheme.filledButtonColors(),
                        shape = FinanceTheme.inputShape
                    ) {
                        Text("Guardar nombre")
                    }
                }
            }

            item {
                SectionLabel(text = "SERVIDOR REMOTO (CLOUDFLARE WORKER)")
                Spacer(modifier = Modifier.height(6.dp))
                FinanceCard {
                    Text(
                        text = "URL del Worker de vinculación",
                        style = MaterialTheme.typography.titleMedium,
                        color = FinanceTheme.colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = workerUrlInput,
                        onValueChange = { workerUrlInput = it },
                        singleLine = true,
                        shape = FinanceTheme.inputShape,
                        colors = FinanceTheme.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onSaveWorkerUrl(workerUrlInput) },
                            enabled = workerUrlInput.trim().isNotEmpty() && workerUrlInput.trim() != uiState.workerBaseUrl,
                            colors = FinanceTheme.filledButtonColors(),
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

            item {
                SectionLabel(text = "RESPALDO LOCAL (JSON)")
                Spacer(modifier = Modifier.height(6.dp))
                FinanceCard {
                    Text(
                        text = "Copia de seguridad del espacio activo",
                        style = MaterialTheme.typography.titleMedium,
                        color = FinanceTheme.colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Exporta tus movimientos, categorías y gastos fijos en un archivo .json o restaura uno previo.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FinanceTheme.colors.textMuted
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                onExportBackup { wsName, jsonText ->
                                    runCatching {
                                        val safeName = wsName.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24)
                                        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                                        val file = File(dir, "FinanceApp_Backup_$safeName.json")
                                        file.writeText(jsonText, Charsets.UTF_8)
                                        val uri = FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.fileprovider",
                                            file
                                        )
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/json"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            putExtra(Intent.EXTRA_SUBJECT, "Respaldo FinanceApp - $wsName")
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(intent, "Guardar respaldo JSON"))
                                    }.onFailure { err ->
                                        onEmitMessage("Error al exportar respaldo: ${err.message}")
                                    }
                                }
                            },
                            colors = FinanceTheme.filledButtonColors(),
                            shape = FinanceTheme.inputShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Exportar")
                        }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                            shape = FinanceTheme.inputShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Importar")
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
    onDeleteCategoryIfUnused: (id: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<Category?>(null) }

    val filtered = remember(categories, selectedType) {
        categories.filter { it.type == selectedType }
    }

    Column(modifier = modifier.fillMaxSize()) {
        SettingsHeader(
            title = "Categorías",
            onBack = onBack,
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
            } else {
                null
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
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
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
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
                                onCheckedChange = { onToggleCategoryActive(cat.id, it) }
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
    onDeletePaymentMethodIfUnused: (id: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingMethod by remember { mutableStateOf<PaymentMethod?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        SettingsHeader(
            title = "Métodos de pago",
            onBack = onBack,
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
            } else {
                null
            }
        )

        if (!isAdmin) {
            Text(
                text = "Solo los Admins pueden gestionar métodos de pago.",
                style = MaterialTheme.typography.labelMedium,
                color = FinanceTheme.colors.textMuted,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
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
                                onCheckedChange = { onTogglePaymentMethodActive(pm.id, it) }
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
private fun SettingsHeader(
    title: String,
    onBack: () -> Unit,
    trailingAction: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Volver",
                    tint = FinanceTheme.colors.textPrimary
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = FinanceTheme.colors.textPrimary
            )
        }
        trailingAction?.invoke()
    }
}

@Composable
private fun SettingsMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    FinanceCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(FinanceTheme.colors.surfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = FinanceTheme.colors.textPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = FinanceTheme.colors.textPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = FinanceTheme.colors.textMuted
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = FinanceTheme.colors.textMuted
            )
        }
    }
}
