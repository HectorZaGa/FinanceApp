// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hectorzaga.financeapp.domain.model.NotificationPreferences
import com.hectorzaga.financeapp.domain.model.ReminderRule
import com.hectorzaga.financeapp.ui.components.FinanceCard
import com.hectorzaga.financeapp.ui.components.FinanceSegmentedTabs
import com.hectorzaga.financeapp.ui.components.SegmentedTabOption
import com.hectorzaga.financeapp.ui.components.StatusPill
import com.hectorzaga.financeapp.ui.settings.SettingsSectionHeader
import com.hectorzaga.financeapp.ui.settings.SettingsTopBar
import com.hectorzaga.financeapp.ui.theme.FinanceTheme
import java.util.Locale
import java.util.UUID

private val presetDayOptions = listOf(
    0 to "Mismo día",
    1 to "1 día antes",
    2 to "2 días antes",
    5 to "5 días antes",
    7 to "1 semana",
    15 to "Medio mes (15d)",
    30 to "1 mes (30d)"
)

private val presetHours = listOf(
    8 to 0,
    9 to 0,
    12 to 0,
    15 to 0,
    18 to 0,
    20 to 0
)

@Composable
fun NotificationsSettingsView(
    prefs: NotificationPreferences,
    onBackClick: () -> Unit,
    onUpdatePrefs: ((NotificationPreferences) -> NotificationPreferences) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Gastos fijos, 1 = Ingresos fijos
    var showAddDialog by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<ReminderRule?>(null) }

    val isExpenseTab = selectedTab == 0
    val currentRules = if (isExpenseTab) prefs.expenseReminders else prefs.incomeReminders
    val sortedRules = remember(currentRules) {
        currentRules.sortedWith(
            compareByDescending<ReminderRule> { it.daysBefore }
                .thenBy { it.hour }
                .thenBy { it.minute }
        )
    }

    fun updateCurrentList(transform: (List<ReminderRule>) -> List<ReminderRule>) {
        onUpdatePrefs { current ->
            if (isExpenseTab) {
                current.copy(expenseReminders = transform(current.expenseReminders))
            } else {
                current.copy(incomeReminders = transform(current.incomeReminders))
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .navigationBarsPadding()
            .padding(bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SettingsTopBar(
            title = "Notificaciones",
            onBackClick = onBackClick,
            trailingAction = {
                IconButton(onClick = { showAddDialog = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Agregar aviso",
                        tint = FinanceTheme.colors.accentContent
                    )
                }
            }
        )

        // Interruptor general
        Surface(
            color = FinanceTheme.colors.surfaceCard,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, FinanceTheme.colors.outlineGhost),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onUpdatePrefs { it.copy(enabled = !it.enabled) }
                    }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (prefs.enabled) FinanceTheme.colors.accentSoft
                            else FinanceTheme.colors.surfaceElevated
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = if (prefs.enabled) FinanceTheme.colors.accentContent else FinanceTheme.colors.textMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Recordatorios automáticos",
                        style = MaterialTheme.typography.titleSmall,
                        color = FinanceTheme.colors.textPrimary
                    )
                    Text(
                        text = if (prefs.enabled) {
                            "Recibirás avisos según tus horarios configurados."
                        } else {
                            "Pausados temporalmente para todos los fijos."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = FinanceTheme.colors.textMuted
                    )
                }
                Switch(
                    checked = prefs.enabled,
                    onCheckedChange = { enabled -> onUpdatePrefs { it.copy(enabled = enabled) } },
                    colors = FinanceTheme.switchColors()
                )
            }
        }

        // Selector segmentado: Gastos fijos / Ingresos fijos
        FinanceSegmentedTabs(
            options = listOf(
                SegmentedTabOption("Gastos fijos", prefs.expenseReminders.count { it.enabled }),
                SegmentedTabOption("Ingresos fijos", prefs.incomeReminders.count { it.enabled })
            ),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it }
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SettingsSectionHeader(
                title = if (isExpenseTab) "AVISOS DE GASTOS FIJOS" else "AVISOS DE INGRESOS FIJOS"
            )

            if (sortedRules.isEmpty()) {
                FinanceCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Sin avisos programados",
                            style = MaterialTheme.typography.titleSmall,
                            color = FinanceTheme.colors.textPrimary
                        )
                        Text(
                            text = "Agrega cuándo y a qué hora quieres recibir recordatorios.",
                            style = MaterialTheme.typography.bodySmall,
                            color = FinanceTheme.colors.textMuted
                        )
                    }
                }
            } else {
                sortedRules.forEach { rule ->
                    ReminderRuleRowCard(
                        rule = rule,
                        masterEnabled = prefs.enabled,
                        onToggle = { checked ->
                            updateCurrentList { list ->
                                list.map { if (it.id == rule.id) it.copy(enabled = checked) else it }
                            }
                        },
                        onEdit = { editingRule = rule },
                        onDelete = {
                            updateCurrentList { list -> list.filterNot { it.id == rule.id } }
                        }
                    )
                }
            }

            Button(
                onClick = { showAddDialog = true },
                colors = FinanceTheme.filledButtonColors(),
                border = FinanceTheme.filledButtonBorder(),
                shape = FinanceTheme.inputShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isExpenseTab) "Agregar aviso de gasto fijo" else "Agregar aviso de ingreso fijo")
            }
        }

        // Aviso de vencidos / atrasados
        val overdueEnabled = if (isExpenseTab) prefs.notifyOverdueExpenses else prefs.notifyOverdueIncomes
        Surface(
            color = FinanceTheme.colors.surfaceCard,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, FinanceTheme.colors.outlineGhost),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onUpdatePrefs {
                            if (isExpenseTab) it.copy(notifyOverdueExpenses = !it.notifyOverdueExpenses)
                            else it.copy(notifyOverdueIncomes = !it.notifyOverdueIncomes)
                        }
                    }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isExpenseTab) "Avisar gastos vencidos" else "Avisar ingresos sin confirmar",
                        style = MaterialTheme.typography.titleSmall,
                        color = FinanceTheme.colors.textPrimary
                    )
                    Text(
                        text = if (isExpenseTab) {
                            "Envía un recordatorio diario mientras haya un gasto fijo vencido sin pagar."
                        } else {
                            "Envía un recordatorio diario si pasó la fecha esperada y no confirmaste el ingreso."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = FinanceTheme.colors.textMuted
                    )
                }
                Switch(
                    checked = overdueEnabled,
                    onCheckedChange = { checked ->
                        onUpdatePrefs {
                            if (isExpenseTab) it.copy(notifyOverdueExpenses = checked)
                            else it.copy(notifyOverdueIncomes = checked)
                        }
                    },
                    colors = FinanceTheme.switchColors()
                )
            }
        }
    }

    if (showAddDialog) {
        ReminderRuleEditorDialog(
            initialRule = null,
            isExpense = isExpenseTab,
            onDismiss = { showAddDialog = false },
            onSave = { daysBefore, hour, minute, ringAlarm ->
                val newRule = ReminderRule(
                    id = UUID.randomUUID().toString(),
                    daysBefore = daysBefore,
                    hour = hour,
                    minute = minute,
                    enabled = true,
                    ringAlarm = ringAlarm
                )
                updateCurrentList { it + newRule }
                showAddDialog = false
            }
        )
    }

    editingRule?.let { target ->
        ReminderRuleEditorDialog(
            initialRule = target,
            isExpense = isExpenseTab,
            onDismiss = { editingRule = null },
            onSave = { daysBefore, hour, minute, ringAlarm ->
                updateCurrentList { list ->
                    list.map {
                        if (it.id == target.id) {
                            it.copy(
                                daysBefore = daysBefore,
                                hour = hour,
                                minute = minute,
                                ringAlarm = ringAlarm
                            )
                        } else it
                    }
                }
                editingRule = null
            }
        )
    }
}

@Composable
private fun ReminderRuleRowCard(
    rule: ReminderRule,
    masterEnabled: Boolean,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val active = masterEnabled && rule.enabled
    FinanceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(
                        if (active) FinanceTheme.colors.accentSoft
                        else FinanceTheme.colors.surfaceElevated
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = if (active) FinanceTheme.colors.accentContent else FinanceTheme.colors.textMuted,
                    modifier = Modifier.size(19.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = formatDaysBeforeLabel(rule.daysBefore),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (active) FinanceTheme.colors.textPrimary else FinanceTheme.colors.textMuted
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        text = "A las ${formatTime24(rule.hour, rule.minute)}",
                        textColor = if (active) FinanceTheme.colors.accentContent else FinanceTheme.colors.textMuted,
                        backgroundColor = if (active) FinanceTheme.colors.accentSoft else FinanceTheme.colors.surfaceElevated
                    )
                    if (rule.ringAlarm) {
                        StatusPill(
                            text = "Alarma",
                            textColor = FinanceTheme.colors.pending,
                            backgroundColor = FinanceTheme.colors.pendingSoft
                        )
                    }
                }
            }

            IconButton(
                onClick = onEdit,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Editar aviso",
                    tint = FinanceTheme.colors.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Eliminar aviso",
                    tint = FinanceTheme.colors.negative,
                    modifier = Modifier.size(18.dp)
                )
            }
            Switch(
                checked = rule.enabled,
                onCheckedChange = onToggle,
                colors = FinanceTheme.switchColors()
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun ReminderRuleEditorDialog(
    initialRule: ReminderRule?,
    isExpense: Boolean,
    onDismiss: () -> Unit,
    onSave: (daysBefore: Int, hour: Int, minute: Int, ringAlarm: Boolean) -> Unit
) {
    val presetValues = remember { presetDayOptions.map { it.first }.toSet() }
    val initialDays = initialRule?.daysBefore ?: 1
    var isCustomDays by remember(initialRule) { mutableStateOf(initialDays !in presetValues) }
    var selectedDays by remember(initialRule) { mutableIntStateOf(initialDays) }
    var customDaysText by remember(initialRule) { mutableStateOf(initialDays.toString()) }
    var hour by remember(initialRule) { mutableIntStateOf(initialRule?.hour ?: 9) }
    var minute by remember(initialRule) { mutableIntStateOf(initialRule?.minute ?: 0) }
    var ringAlarm by remember(initialRule) { mutableStateOf(initialRule?.ringAlarm ?: false) }

    val effectiveDays = if (isCustomDays) {
        customDaysText.toIntOrNull()?.coerceIn(0, 365)
    } else {
        selectedDays
    }
    val canSave = effectiveDays != null
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = FinanceTheme.colors.surfaceCard,
        tonalElevation = 0.dp,
        modifier = Modifier.statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Encabezado estilo sheet con ícono y resumen en vivo
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (ringAlarm) FinanceTheme.colors.pendingSoft
                            else FinanceTheme.colors.accentSoft
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (ringAlarm) Icons.Rounded.Alarm else Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = if (ringAlarm) FinanceTheme.colors.pending else FinanceTheme.colors.accentContent,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (initialRule == null) {
                            if (isExpense) "Nuevo aviso de gasto fijo" else "Nuevo aviso de ingreso fijo"
                        } else {
                            "Editar aviso"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = FinanceTheme.colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val summaryLine = if (effectiveDays != null) {
                        val alarmSuffix = if (ringAlarm) " · Con alarma" else ""
                        "${formatDaysBeforeLabel(effectiveDays)} · ${formatTime24(hour, minute)}$alarmSuffix"
                    } else {
                        "Ingresa una cantidad válida de días"
                    }
                    Text(
                        text = summaryLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (effectiveDays != null) FinanceTheme.colors.accentContent else FinanceTheme.colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(color = FinanceTheme.colors.outlineGhost)

            // 1. Anticipación
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "ANTICIPACIÓN",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = FinanceTheme.colors.textMuted
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presetDayOptions.forEach { (days, label) ->
                        FilterChip(
                            selected = !isCustomDays && selectedDays == days,
                            onClick = {
                                isCustomDays = false
                                selectedDays = days
                                customDaysText = days.toString()
                            },
                            label = { Text(label, maxLines = 1) }
                        )
                    }
                    FilterChip(
                        selected = isCustomDays,
                        onClick = { isCustomDays = true },
                        label = { Text("Personalizado", maxLines = 1) }
                    )
                }

                if (isCustomDays) {
                    OutlinedTextField(
                        value = customDaysText,
                        onValueChange = { input ->
                            if (input.isEmpty() || (input.length <= 3 && input.all { it.isDigit() })) {
                                customDaysText = input
                            }
                        },
                        label = { Text("Días antes (0 = mismo día)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = FinanceTheme.inputShape,
                        colors = FinanceTheme.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 2. Hora del aviso
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "HORA DEL RECORDATORIO",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = FinanceTheme.colors.textMuted
                )

                // Horas rápidas
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presetHours.forEach { (h, m) ->
                        FilterChip(
                            selected = hour == h && minute == m,
                            onClick = {
                                hour = h
                                minute = m
                            },
                            label = { Text(formatTime24(h, m), maxLines = 1) }
                        )
                    }
                }

                // Selector fino de Hora y Minuto con espacio amplio y controles cuadrados redondeados
                Surface(
                    color = FinanceTheme.colors.surfaceElevated,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, FinanceTheme.colors.outlineGhost),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TimeStepperColumn(
                            label = "Hora",
                            value = String.format(Locale.US, "%02d", hour),
                            onDecrement = { hour = (hour + 23) % 24 },
                            onIncrement = { hour = (hour + 1) % 24 },
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = ":",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = FinanceTheme.colors.textMuted,
                            modifier = Modifier.padding(top = 14.dp)
                        )
                        TimeStepperColumn(
                            label = "Minuto",
                            value = String.format(Locale.US, "%02d", minute),
                            onDecrement = { minute = (minute + 55) % 60 },
                            onIncrement = { minute = (minute + 5) % 60 },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 3. Toggle opcional de alarma sonora para este aviso
            Surface(
                onClick = { ringAlarm = !ringAlarm },
                color = if (ringAlarm) {
                    FinanceTheme.colors.pendingSoft.copy(alpha = 0.45f)
                } else {
                    FinanceTheme.colors.surfaceElevated
                },
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    1.dp,
                    if (ringAlarm) FinanceTheme.colors.pending.copy(alpha = 0.6f)
                    else FinanceTheme.colors.outlineGhost
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (ringAlarm) FinanceTheme.colors.pendingSoft
                                    else FinanceTheme.colors.surfaceCard
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Alarm,
                                contentDescription = null,
                                tint = if (ringAlarm) FinanceTheme.colors.pending else FinanceTheme.colors.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Sonar alarma",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = FinanceTheme.colors.textPrimary
                            )
                            Text(
                                text = "Reproduce sonido de alarma y vibración además de la notificación.",
                                style = MaterialTheme.typography.bodySmall,
                                color = FinanceTheme.colors.textMuted
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = ringAlarm,
                        onCheckedChange = { ringAlarm = it },
                        colors = FinanceTheme.switchColors()
                    )
                }
            }

            // Acciones uniformes de ancho completo
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = FinanceTheme.inputShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Text(
                        text = "Cancelar",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = {
                        val d = effectiveDays ?: return@Button
                        onSave(d, hour, minute, ringAlarm)
                    },
                    enabled = canSave,
                    colors = FinanceTheme.filledButtonColors(),
                    border = FinanceTheme.filledButtonBorder(),
                    shape = FinanceTheme.inputShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .fillMaxHeight()
                ) {
                    Text(
                        text = "Guardar",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun TimeStepperColumn(
    label: String,
    value: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = FinanceTheme.colors.textMuted
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                onClick = onDecrement,
                color = FinanceTheme.colors.surfaceCard,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, FinanceTheme.colors.outlineGhost),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "Disminuir $label",
                        tint = FinanceTheme.colors.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = FinanceTheme.colors.textPrimary
            )
            Surface(
                onClick = onIncrement,
                color = FinanceTheme.colors.surfaceCard,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, FinanceTheme.colors.outlineGhost),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Aumentar $label",
                        tint = FinanceTheme.colors.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

fun formatDaysBeforeLabel(daysBefore: Int): String = when (daysBefore) {
    0 -> "El mismo día"
    1 -> "1 día antes"
    7 -> "1 semana antes (7 días)"
    15 -> "Medio mes antes (15 días)"
    30 -> "1 mes antes (30 días)"
    else -> "$daysBefore días antes"
}

private fun formatTime24(hour: Int, minute: Int): String =
    String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))
