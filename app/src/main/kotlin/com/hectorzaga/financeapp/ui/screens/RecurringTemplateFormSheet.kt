package com.hectorzaga.financeapp.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.hectorzaga.financeapp.domain.model.Category
import com.hectorzaga.financeapp.domain.model.CurrencyCode
import com.hectorzaga.financeapp.domain.model.RecurringFrequency
import com.hectorzaga.financeapp.domain.model.RecurringTemplate
import com.hectorzaga.financeapp.domain.model.TransactionType
import com.hectorzaga.financeapp.domain.model.WorkspaceMember
import com.hectorzaga.financeapp.domain.rules.FinanceRules
import com.hectorzaga.financeapp.ui.components.CategoryIconHelper
import com.hectorzaga.financeapp.ui.theme.FinanceTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val templateDateFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale("es", "PE"))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringTemplateFormSheet(
    currency: CurrencyCode,
    categories: List<Category>,
    members: List<WorkspaceMember>,
    editingTemplate: RecurringTemplate? = null,
    onDismiss: () -> Unit,
    onSubmitCreate: (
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
        notes: String
    ) -> Unit,
    onSubmitUpdate: (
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
        applyToPendingFromEpochDay: Long?
    ) -> Unit
) {
    val today = remember { LocalDate.now() }
    var type by remember(editingTemplate) {
        mutableStateOf(editingTemplate?.type ?: TransactionType.EXPENSE)
    }
    var name by remember(editingTemplate) {
        mutableStateOf(editingTemplate?.name ?: "")
    }
    var description by remember(editingTemplate) {
        mutableStateOf(editingTemplate?.description ?: "")
    }
    var amountText by remember(editingTemplate) {
        mutableStateOf(
            editingTemplate?.let {
                String.format(Locale.US, "%.2f", it.expectedAmountCents / 100.0)
            } ?: ""
        )
    }
    var frequency by remember(editingTemplate) {
        mutableStateOf(editingTemplate?.frequency ?: RecurringFrequency.MONTHLY)
    }
    var customIntervalText by remember(editingTemplate) {
        mutableStateOf((editingTemplate?.customIntervalDays ?: 30).toString())
    }
    var dueDayText by remember(editingTemplate) {
        mutableStateOf((editingTemplate?.dueDayOfMonth ?: today.dayOfMonth).toString())
    }
    var startDateEpochDay by remember(editingTemplate) {
        mutableLongStateOf(editingTemplate?.startDateEpochDay ?: today.toEpochDay())
    }
    var endDateEpochDay by remember(editingTemplate) {
        mutableStateOf(editingTemplate?.endDateEpochDay)
    }
    var responsibleUserId by remember(editingTemplate) {
        mutableStateOf(editingTemplate?.responsibleUserId)
    }
    var isActive by remember(editingTemplate) {
        mutableStateOf(editingTemplate?.isActive ?: true)
    }
    var notes by remember(editingTemplate) {
        mutableStateOf(editingTemplate?.notes ?: "")
    }
    var applyToFuturePending by remember(editingTemplate) {
        mutableStateOf(true)
    }

    val availableCategories = remember(categories, type, editingTemplate) {
        categories.filter { cat ->
            cat.type == type && (cat.isActive || cat.id == editingTemplate?.categoryId)
        }
    }
    var selectedCategoryId by remember(editingTemplate) {
        mutableStateOf(editingTemplate?.categoryId ?: "")
    }
    LaunchedEffect(availableCategories) {
        if (availableCategories.none { it.id == selectedCategoryId }) {
            selectedCategoryId = availableCategories.firstOrNull()?.id ?: ""
        }
    }

    var pickingStartDate by remember { mutableStateOf(false) }
    var pickingEndDate by remember { mutableStateOf(false) }

    val parsedCents = FinanceRules.parseAmountToCents(amountText)
    val parsedDueDay = dueDayText.toIntOrNull()?.coerceIn(1, 31)
    val parsedInterval = customIntervalText.toIntOrNull()
    val intervalValid = frequency != RecurringFrequency.CUSTOM || (parsedInterval != null && parsedInterval > 0)
    val endAfterStart = endDateEpochDay == null || endDateEpochDay!! >= startDateEpochDay
    val canSave = name.trim().isNotEmpty() &&
        parsedCents != null && parsedCents > 0L &&
        selectedCategoryId.isNotEmpty() &&
        parsedDueDay != null &&
        intervalValid &&
        endAfterStart

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = FinanceTheme.colors.surfaceCard
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (editingTemplate == null) "Registrar gasto recurrente" else "Editar plantilla recurrente",
                style = MaterialTheme.typography.titleLarge,
                color = FinanceTheme.colors.textPrimary
            )

            // Tipo (solo editable al crear)
            if (editingTemplate == null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RecurringTypeToggle(
                        label = "Gasto fijo",
                        selected = type == TransactionType.EXPENSE,
                        activeColor = FinanceTheme.colors.negative,
                        activeBg = FinanceTheme.colors.negativeSoft,
                        onClick = { type = TransactionType.EXPENSE },
                        modifier = Modifier.weight(1f)
                    )
                    RecurringTypeToggle(
                        label = "Ingreso fijo",
                        selected = type == TransactionType.INCOME,
                        activeColor = FinanceTheme.colors.positive,
                        activeBg = FinanceTheme.colors.positiveSoft,
                        onClick = { type = TransactionType.INCOME },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nombre") },
                placeholder = { Text("Ej. Internet, Alquiler, Netflix") },
                singleLine = true,
                shape = FinanceTheme.inputShape,
                colors = FinanceTheme.outlinedTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                    modifier = Modifier.weight(1.3f)
                )

                OutlinedTextField(
                    value = dueDayText,
                    onValueChange = { input ->
                        if (input.length <= 2 && input.all { it.isDigit() }) {
                            dueDayText = input
                        }
                    },
                    label = { Text("Día venc.") },
                    placeholder = { Text("1-31") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = FinanceTheme.inputShape,
                    colors = FinanceTheme.outlinedTextFieldColors(),
                    modifier = Modifier.weight(0.9f)
                )
            }

            // Frecuencia
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Frecuencia",
                    style = MaterialTheme.typography.labelLarge,
                    color = FinanceTheme.colors.textMuted
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RecurringFrequency.entries.forEach { freq ->
                        FilterChip(
                            selected = frequency == freq,
                            onClick = { frequency = freq },
                            label = { Text(freq.label) }
                        )
                    }
                }
            }

            if (frequency == RecurringFrequency.CUSTOM) {
                OutlinedTextField(
                    value = customIntervalText,
                    onValueChange = { input ->
                        if (input.length <= 3 && input.all { it.isDigit() }) {
                            customIntervalText = input
                        }
                    },
                    label = { Text("Cada cuántos días") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = FinanceTheme.inputShape,
                    colors = FinanceTheme.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Categoría
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Categoría",
                    style = MaterialTheme.typography.labelLarge,
                    color = FinanceTheme.colors.textMuted
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    availableCategories.forEach { cat ->
                        val catColor = CategoryIconHelper.parseColor(cat.colorHex)
                        FilterChip(
                            selected = cat.id == selectedCategoryId,
                            onClick = { selectedCategoryId = cat.id },
                            leadingIcon = {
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
                            },
                            label = { Text(cat.name) }
                        )
                    }
                }
            }

            // Fechas inicio / fin
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Inicio",
                        style = MaterialTheme.typography.labelMedium,
                        color = FinanceTheme.colors.textMuted
                    )
                    OutlinedButton(
                        onClick = { if (editingTemplate == null) pickingStartDate = true },
                        enabled = editingTemplate == null,
                        shape = FinanceTheme.inputShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = LocalDate.ofEpochDay(startDateEpochDay).format(templateDateFormatter),
                            maxLines = 1
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Fin (opcional)",
                        style = MaterialTheme.typography.labelMedium,
                        color = FinanceTheme.colors.textMuted
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { pickingEndDate = true },
                            shape = FinanceTheme.inputShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            val currentEnd = endDateEpochDay
                            Text(
                                text = currentEnd?.let {
                                    LocalDate.ofEpochDay(it).format(templateDateFormatter)
                                } ?: "Sin fin",
                                maxLines = 1
                            )
                        }
                        if (endDateEpochDay != null) {
                            IconButton(
                                onClick = { endDateEpochDay = null },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Quitar fecha fin",
                                    tint = FinanceTheme.colors.textMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (!endAfterStart) {
                Text(
                    text = "La fecha de fin no puede ser anterior a la fecha de inicio.",
                    style = MaterialTheme.typography.labelMedium,
                    color = FinanceTheme.colors.negative
                )
            }

            // Responsable
            if (members.size > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Responsable (opcional)",
                        style = MaterialTheme.typography.labelLarge,
                        color = FinanceTheme.colors.textMuted
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = responsibleUserId == null,
                            onClick = { responsibleUserId = null },
                            label = { Text("Cualquiera") }
                        )
                        members.forEach { m ->
                            FilterChip(
                                selected = responsibleUserId == m.userId,
                                onClick = { responsibleUserId = m.userId },
                                label = { Text(m.displayName) }
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Descripción (opcional)") },
                singleLine = true,
                shape = FinanceTheme.inputShape,
                colors = FinanceTheme.outlinedTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Observaciones (opcional)") },
                maxLines = 2,
                shape = FinanceTheme.inputShape,
                colors = FinanceTheme.outlinedTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            if (editingTemplate != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Aplicar a obligaciones futuras pendientes",
                            style = MaterialTheme.typography.bodyMedium,
                            color = FinanceTheme.colors.textPrimary
                        )
                        Text(
                            text = "Nunca modifica obligaciones pasadas o con pagos registrados.",
                            style = MaterialTheme.typography.labelMedium,
                            color = FinanceTheme.colors.textMuted
                        )
                    }
                    Switch(
                        checked = applyToFuturePending,
                        onCheckedChange = { applyToFuturePending = it }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = FinanceTheme.inputShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancelar")
                }
                Button(
                    onClick = {
                        val cents = parsedCents ?: return@Button
                        val dueDay = parsedDueDay ?: return@Button
                        val interval = if (frequency == RecurringFrequency.CUSTOM) parsedInterval else null
                        if (editingTemplate == null) {
                            onSubmitCreate(
                                type,
                                name.trim(),
                                description.trim(),
                                cents,
                                selectedCategoryId,
                                frequency,
                                interval,
                                startDateEpochDay,
                                endDateEpochDay,
                                dueDay,
                                responsibleUserId,
                                notes.trim()
                            )
                        } else {
                            val fromEpoch = if (applyToFuturePending) today.withDayOfMonth(1).toEpochDay() else null
                            onSubmitUpdate(
                                editingTemplate.id,
                                name.trim(),
                                description.trim(),
                                cents,
                                selectedCategoryId,
                                frequency,
                                interval,
                                endDateEpochDay,
                                dueDay,
                                responsibleUserId,
                                isActive,
                                notes.trim(),
                                fromEpoch
                            )
                        }
                    },
                    enabled = canSave,
                    colors = FinanceTheme.filledButtonColors(),
                    border = FinanceTheme.filledButtonBorder(),
                    shape = FinanceTheme.inputShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (editingTemplate == null) "Guardar" else "Actualizar")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (pickingStartDate) {
        val initMillis = LocalDate.ofEpochDay(startDateEpochDay)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val state = rememberDatePickerState(initialSelectedDateMillis = initMillis)
        DatePickerDialog(
            onDismissRequest = { pickingStartDate = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            val date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            startDateEpochDay = date.toEpochDay()
                            dueDayText = date.dayOfMonth.toString()
                        }
                        pickingStartDate = false
                    }
                ) { Text("Aceptar") }
            },
            dismissButton = {
                TextButton(onClick = { pickingStartDate = false }) { Text("Cancelar") }
            }
        ) { DatePicker(state = state) }
    }

    if (pickingEndDate) {
        val initEpoch = endDateEpochDay ?: today.plusMonths(6).toEpochDay()
        val initMillis = LocalDate.ofEpochDay(initEpoch)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val state = rememberDatePickerState(initialSelectedDateMillis = initMillis)
        DatePickerDialog(
            onDismissRequest = { pickingEndDate = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            endDateEpochDay = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                                .toEpochDay()
                        }
                        pickingEndDate = false
                    }
                ) { Text("Aceptar") }
            },
            dismissButton = {
                TextButton(onClick = { pickingEndDate = false }) { Text("Cancelar") }
            }
        ) { DatePicker(state = state) }
    }
}

@Composable
private fun RecurringTypeToggle(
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
