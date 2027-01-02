// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.hectorzaga.financeapp.domain.model.Category
import com.hectorzaga.financeapp.domain.model.CurrencyCode
import com.hectorzaga.financeapp.domain.model.PaymentMethod
import com.hectorzaga.financeapp.domain.model.Transaction
import com.hectorzaga.financeapp.domain.model.TransactionType
import com.hectorzaga.financeapp.domain.model.WorkspaceRole
import com.hectorzaga.financeapp.domain.model.sortedForTransactionType
import com.hectorzaga.financeapp.domain.rules.FinanceRules
import com.hectorzaga.financeapp.ocr.ReceiptOcrHelper
import com.hectorzaga.financeapp.ocr.ReceiptQrHelper
import com.hectorzaga.financeapp.ui.TransactionFormDraft
import com.hectorzaga.financeapp.ui.components.CategoryIconHelper
import com.hectorzaga.financeapp.ui.theme.FinanceTheme
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val shortDateFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale("es", "PE"))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionFormSheet(
    currency: CurrencyCode,
    categories: List<Category>,
    paymentMethods: List<PaymentMethod>,
    actorRole: WorkspaceRole,
    editingTransaction: Transaction? = null,
    initialDraft: TransactionFormDraft? = null,
    onSaveDraft: (TransactionFormDraft?) -> Unit = {},
    onDismiss: () -> Unit,
    onSubmit: (
        type: TransactionType,
        description: String,
        amountCents: Long,
        occurredOnEpochDay: Long,
        categoryId: String,
        paymentMethodId: String,
        isBilled: Boolean,
        notes: String
    ) -> Unit
) {
    val todayEpochDay = remember { LocalDate.now().toEpochDay() }
    val draft = if (editingTransaction == null) initialDraft else null

    var type by remember(editingTransaction, draft) {
        mutableStateOf(editingTransaction?.type ?: draft?.type ?: TransactionType.EXPENSE)
    }
    var description by remember(editingTransaction, draft) {
        mutableStateOf(editingTransaction?.description ?: draft?.description ?: "")
    }
    var amountText by remember(editingTransaction, draft) {
        mutableStateOf(
            editingTransaction?.let {
                String.format(Locale.US, "%.2f", it.amountCents / 100.0)
            } ?: draft?.amountText ?: ""
        )
    }
    var occurredOnEpochDay by remember(editingTransaction, draft) {
        mutableLongStateOf(editingTransaction?.occurredOnEpochDay ?: draft?.occurredOnEpochDay ?: todayEpochDay)
    }
    var isBilled by remember(editingTransaction, draft) {
        mutableStateOf(editingTransaction?.isBilled ?: draft?.isBilled ?: false)
    }
    var notes by remember(editingTransaction, draft) {
        mutableStateOf(editingTransaction?.notes ?: draft?.notes ?: "")
    }

    val availableCategories = remember(categories, type, editingTransaction) {
        categories.filter { cat ->
            cat.type == type && (cat.isActive || cat.id == editingTransaction?.categoryId)
        }
    }
    val availableMethods = remember(paymentMethods, type, editingTransaction) {
        paymentMethods
            .filter { pm -> pm.isActive || pm.id == editingTransaction?.paymentMethodId }
            .sortedForTransactionType(type)
    }

    var selectedCategoryId by remember(editingTransaction, draft) {
        mutableStateOf(editingTransaction?.categoryId ?: draft?.categoryId ?: "")
    }
    var selectedMethodId by remember(editingTransaction, draft) {
        mutableStateOf(editingTransaction?.paymentMethodId ?: draft?.paymentMethodId ?: "")
    }

    LaunchedEffect(availableCategories) {
        if (availableCategories.none { it.id == selectedCategoryId }) {
            selectedCategoryId = availableCategories.firstOrNull()?.id ?: ""
        }
    }
    LaunchedEffect(availableMethods, type) {
        if (availableMethods.none { it.id == selectedMethodId }) {
            selectedMethodId = availableMethods.firstOrNull()?.id ?: ""
        }
    }

    fun currentDraft(): TransactionFormDraft = TransactionFormDraft(
        type = type,
        description = description,
        amountText = amountText,
        occurredOnEpochDay = occurredOnEpochDay,
        categoryId = selectedCategoryId,
        paymentMethodId = selectedMethodId,
        isBilled = isBilled,
        notes = notes
    )

    fun resetToDefault() {
        type = TransactionType.EXPENSE
        description = ""
        amountText = ""
        occurredOnEpochDay = todayEpochDay
        isBilled = false
        notes = ""
        selectedCategoryId = ""
        selectedMethodId = ""
        onSaveDraft(null)
    }

    fun handleDismiss() {
        if (editingTransaction == null) {
            val d = currentDraft()
            onSaveDraft(if (d.hasContent()) d else null)
        }
        onDismiss()
    }

    var showDatePicker by remember { mutableStateOf(false) }

    // Estado y launchers de OCR para leer boletas/facturas desde cámara o galería
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isScanningReceipt by remember { mutableStateOf(false) }
    var ocrStatusMessage by remember { mutableStateOf<String?>(null) }
    var ocrStatusIsError by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    fun processReceiptUri(uri: Uri) {
        scope.launch {
            isScanningReceipt = true
            ocrStatusMessage = null
            ocrStatusIsError = false
            val result = ReceiptOcrHelper.scanReceiptFromUri(
                context = context,
                imageUri = uri,
                categories = categories,
                currency = currency
            )
            result.onSuccess { parsed ->
                parsed.totalAmountCents?.takeIf { it > 0L }?.let { totalCents ->
                    amountText = String.format(Locale.US, "%.2f", totalCents / 100.0)
                }
                if (parsed.formattedDescription.isNotBlank()) {
                    description = parsed.formattedDescription
                }
                if (parsed.isBilled) {
                    isBilled = true
                }
                parsed.detectedEpochDay?.let { epochDay ->
                    occurredOnEpochDay = epochDay
                }
                parsed.suggestedCategoryId?.let { catId ->
                    if (availableCategories.any { it.id == catId }) {
                        selectedCategoryId = catId
                    }
                }
                if (notes.isBlank()) {
                    val noteParts = listOfNotNull(parsed.documentTypeLabel, parsed.merchantName)
                    if (noteParts.isNotEmpty()) {
                        notes = noteParts.joinToString(" · ")
                    }
                }
                val docLabel = parsed.documentTypeLabel ?: "Comprobante"
                val totalStr = parsed.totalAmountCents?.let { currency.formatCents(it) } ?: "sin total"
                ocrStatusMessage = if (parsed.items.isNotEmpty()) {
                    "$docLabel leído: ${parsed.items.size} ítem(s) · Total $totalStr"
                } else {
                    "$docLabel leído · Total $totalStr (revisa el detalle)"
                }
                ocrStatusIsError = false
            }.onFailure { err ->
                ocrStatusMessage = err.message ?: "No se pudo leer la imagen."
                ocrStatusIsError = true
            }
            isScanningReceipt = false
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (success && uri != null) {
            processReceiptUri(uri)
        }
    }

    val pickPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            processReceiptUri(uri)
        }
    }

    var qrScanMode by remember { mutableStateOf(false) }
    var pendingQrCameraUri by remember { mutableStateOf<Uri?>(null) }

    fun processQrUri(uri: Uri) {
        scope.launch {
            isScanningReceipt = true
            ocrStatusMessage = null
            ocrStatusIsError = false
            val result = ReceiptQrHelper.scanQrFromUri(context, uri, availableCategories)
            isScanningReceipt = false
            result.onSuccess { qr ->
                if (!qr.amountText.isNullOrBlank()) {
                    amountText = qr.amountText
                }
                if (!qr.suggestedDescription.isNullOrBlank() && description.isBlank()) {
                    description = qr.suggestedDescription
                }
                if (!qr.suggestedCategoryId.isNullOrBlank()) {
                    selectedCategoryId = qr.suggestedCategoryId
                }
                if (qr.notesSummary.isNotBlank()) {
                    notes = if (notes.isBlank()) qr.notesSummary else "$notes\n${qr.notesSummary}"
                }
                ocrStatusMessage = "QR leído (${qr.fieldCount} dato(s) extraídos)"
                ocrStatusIsError = false
            }.onFailure { err ->
                ocrStatusMessage = err.message ?: "No se pudo leer el código QR"
                ocrStatusIsError = true
            }
        }
    }

    val qrCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingQrCameraUri
        pendingQrCameraUri = null
        if (success && uri != null) {
            processQrUri(uri)
        }
    }

    val qrGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            processQrUri(uri)
        }
    }

    val parsedCents = FinanceRules.parseAmountToCents(amountText)
    val isAmountValid = parsedCents != null && parsedCents > 0L
    val canSave = description.trim().isNotEmpty() &&
        isAmountValid &&
        selectedCategoryId.isNotEmpty() &&
        selectedMethodId.isNotEmpty()

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = { handleDismiss() },
        sheetState = sheetState,
        containerColor = FinanceTheme.colors.surfaceCard,
        tonalElevation = 0.dp,
        modifier = Modifier.statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editingTransaction == null) "Nuevo movimiento" else "Editar movimiento",
                    style = MaterialTheme.typography.titleLarge,
                    color = FinanceTheme.colors.textPrimary
                )
                if (editingTransaction == null && currentDraft().hasContent()) {
                    TextButton(onClick = { resetToDefault() }) {
                        Text("Limpiar", color = FinanceTheme.colors.accentContent)
                    }
                }
            }

            if (actorRole.requiresAdminApproval) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(FinanceTheme.colors.pendingSoft)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = FinanceTheme.colors.pending,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Como Editor, este registro quedará pendiente hasta que un Admin lo apruebe.",
                        style = MaterialTheme.typography.labelMedium,
                        color = FinanceTheme.colors.pending
                    )
                }
            }

            // Tipo: Gasto / Ingreso
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TypeToggleButton(
                    label = "Gasto",
                    selected = type == TransactionType.EXPENSE,
                    activeColor = FinanceTheme.colors.negative,
                    activeBg = FinanceTheme.colors.negativeSoft,
                    onClick = { type = TransactionType.EXPENSE },
                    modifier = Modifier.weight(1f)
                )
                TypeToggleButton(
                    label = "Ingreso",
                    selected = type == TransactionType.INCOME,
                    activeColor = FinanceTheme.colors.positive,
                    activeBg = FinanceTheme.colors.positiveSoft,
                    onClick = { type = TransactionType.INCOME },
                    modifier = Modifier.weight(1f)
                )
            }

            // Escáner OCR de boletas/facturas (solo para gastos)
            if (type == TransactionType.EXPENSE) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(FinanceTheme.inputShape)
                        .background(FinanceTheme.colors.surfaceElevated)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (qrScanMode) Icons.Rounded.QrCodeScanner else Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = FinanceTheme.colors.accentContent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (qrScanMode) "Leer QR de boleta / gasto" else "Escanear boleta o factura (OCR)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = FinanceTheme.colors.textPrimary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            FilterChip(
                                selected = !qrScanMode,
                                onClick = { qrScanMode = false },
                                label = { Text("OCR") }
                            )
                            FilterChip(
                                selected = qrScanMode,
                                onClick = { qrScanMode = true },
                                label = { Text("QR") }
                            )
                        }
                    }

                    if (isScanningReceipt) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = FinanceTheme.colors.accentContent
                            )
                            Text(
                                text = if (qrScanMode) "Leyendo código QR del comprobante..." else "Analizando boleta y extrayendo ítems...",
                                style = MaterialTheme.typography.bodySmall,
                                color = FinanceTheme.colors.textMuted
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        val uri = ReceiptOcrHelper.createTempReceiptUri(context)
                                        if (qrScanMode) {
                                            pendingQrCameraUri = uri
                                            qrCameraLauncher.launch(uri)
                                        } else {
                                            pendingCameraUri = uri
                                            takePictureLauncher.launch(uri)
                                        }
                                    }.onFailure { err ->
                                        ocrStatusMessage = "No se pudo abrir la cámara: ${err.message}"
                                        ocrStatusIsError = true
                                    }
                                },
                                shape = FinanceTheme.inputShape,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoCamera,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (qrScanMode) "Foto QR" else "Tomar foto")
                            }
                            OutlinedButton(
                                onClick = {
                                    val req = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    if (qrScanMode) qrGalleryLauncher.launch(req) else pickPhotoLauncher.launch(req)
                                },
                                shape = FinanceTheme.inputShape,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoLibrary,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (qrScanMode) "QR galería" else "Galería")
                            }
                        }
                    }

                    ocrStatusMessage?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (ocrStatusIsError) FinanceTheme.colors.negative else FinanceTheme.colors.positive
                        )
                    }
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { input ->
                    if (input.isEmpty() || Regex("^\\d*[.,]?\\d{0,2}$").matches(input)) {
                        amountText = input
                    }
                },
                label = { Text("Importe (${currency.symbol})") },
                prefix = {
                    Text(
                        text = "${currency.symbol} ",
                        fontWeight = FontWeight.SemiBold,
                        color = FinanceTheme.colors.textPrimary
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = FinanceTheme.inputShape,
                colors = FinanceTheme.outlinedTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Descripción") },
                placeholder = {
                    Text(
                        if (type == TransactionType.EXPENSE) "Ej. Supermercado, Internet o detalle de boleta"
                        else "Ej. Sueldo, Proyecto freelance"
                    )
                },
                minLines = 1,
                maxLines = 6,
                shape = FinanceTheme.inputShape,
                colors = FinanceTheme.outlinedTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            // Fecha rápida + selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Fecha",
                    style = MaterialTheme.typography.labelLarge,
                    color = FinanceTheme.colors.textMuted
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = occurredOnEpochDay == todayEpochDay,
                        onClick = { occurredOnEpochDay = todayEpochDay },
                        label = { Text("Hoy") }
                    )
                    FilterChip(
                        selected = occurredOnEpochDay == todayEpochDay - 1L,
                        onClick = { occurredOnEpochDay = todayEpochDay - 1L },
                        label = { Text("Ayer") }
                    )
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        shape = FinanceTheme.inputShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarToday,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = LocalDate.ofEpochDay(occurredOnEpochDay).format(shortDateFormatter),
                            maxLines = 1
                        )
                    }
                }
            }

            // Categoría
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Categoría",
                    style = MaterialTheme.typography.labelLarge,
                    color = FinanceTheme.colors.textMuted
                )
                if (availableCategories.isEmpty()) {
                    Text(
                        text = "No hay categorías activas para este tipo.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FinanceTheme.colors.negative
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        availableCategories.forEach { cat ->
                            val catColor = CategoryIconHelper.parseColor(cat.colorHex)
                            val isSelected = cat.id == selectedCategoryId
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedCategoryId = cat.id },
                                leadingIcon = {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = CategoryIconHelper.iconFor(cat.iconKey),
                                            contentDescription = null,
                                            tint = FinanceTheme.colors.onAccent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(catColor.copy(alpha = 0.22f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = CategoryIconHelper.iconFor(cat.iconKey),
                                                contentDescription = null,
                                                tint = catColor,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                },
                                label = { Text(cat.name) }
                            )
                        }
                    }
                }
            }

            // Método de pago
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (type == TransactionType.INCOME) "Método de recepción" else "Método de pago",
                    style = MaterialTheme.typography.labelLarge,
                    color = FinanceTheme.colors.textMuted
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    availableMethods.forEach { pm ->
                        FilterChip(
                            selected = pm.id == selectedMethodId,
                            onClick = { selectedMethodId = pm.id },
                            leadingIcon = {
                                Icon(
                                    imageVector = CategoryIconHelper.iconFor(pm.iconKey),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(pm.name) }
                        )
                    }
                }
            }

            if (type == TransactionType.EXPENSE) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(FinanceTheme.inputShape)
                        .background(FinanceTheme.colors.surfaceElevated)
                        .clickable { isBilled = !isBilled }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Gasto facturado",
                            style = MaterialTheme.typography.titleSmall,
                            color = FinanceTheme.colors.textPrimary
                        )
                        Text(
                            text = if (isBilled) "Sí, cuenta con factura o comprobante" else "No facturado",
                            style = MaterialTheme.typography.labelMedium,
                            color = FinanceTheme.colors.textMuted
                        )
                    }
                    Switch(
                        checked = isBilled,
                        onCheckedChange = { isBilled = it },
                        colors = FinanceTheme.switchColors()
                    )
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Observaciones (opcional)") },
                maxLines = 3,
                shape = FinanceTheme.inputShape,
                colors = FinanceTheme.outlinedTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { handleDismiss() },
                    shape = FinanceTheme.inputShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancelar")
                }
                Button(
                    onClick = {
                        val cents = parsedCents ?: return@Button
                        if (editingTransaction == null) {
                            onSaveDraft(null)
                        }
                        onSubmit(
                            type,
                            description.trim(),
                            cents,
                            occurredOnEpochDay,
                            selectedCategoryId,
                            selectedMethodId,
                            type == TransactionType.EXPENSE && isBilled,
                            notes.trim()
                        )
                    },
                    enabled = canSave,
                    colors = FinanceTheme.filledButtonColors(),
                    border = FinanceTheme.filledButtonBorder(),
                    shape = FinanceTheme.inputShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (editingTransaction == null) "Guardar" else "Actualizar")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showDatePicker) {
        val initialMillis = LocalDate.ofEpochDay(occurredOnEpochDay)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            occurredOnEpochDay = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                                .toEpochDay()
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Aceptar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancelar")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun TypeToggleButton(
    label: String,
    selected: Boolean,
    activeColor: androidx.compose.ui.graphics.Color,
    activeBg: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(FinanceTheme.inputShape)
            .background(if (selected) activeBg else FinanceTheme.colors.surfaceElevated)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) activeColor else FinanceTheme.colors.textMuted
        )
    }
}
