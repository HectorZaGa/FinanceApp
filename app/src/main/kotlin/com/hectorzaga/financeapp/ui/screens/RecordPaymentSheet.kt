// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Button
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.hectorzaga.financeapp.domain.model.CurrencyCode
import com.hectorzaga.financeapp.domain.model.PaymentMethod
import com.hectorzaga.financeapp.domain.model.RecurringOccurrence
import com.hectorzaga.financeapp.domain.model.TransactionType
import com.hectorzaga.financeapp.domain.model.WorkspaceRole
import com.hectorzaga.financeapp.domain.model.sortedForTransactionType
import com.hectorzaga.financeapp.domain.rules.FinanceRules
import com.hectorzaga.financeapp.ui.components.CategoryIconHelper
import com.hectorzaga.financeapp.ui.theme.FinanceTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val paymentDateFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale("es", "PE"))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordPaymentSheet(
    occurrence: RecurringOccurrence,
    isIncome: Boolean,
    defaultLateFeeCents: Long,
    currency: CurrencyCode,
    paymentMethods: List<PaymentMethod>,
    actorRole: WorkspaceRole,
    onDismiss: () -> Unit,
    onConfirmPayment: (
        amountCents: Long,
        lateFeeCents: Long,
        paidOnEpochDay: Long,
        paymentMethodId: String,
        isBilled: Boolean,
        notes: String
    ) -> Unit
) {
    val todayEpochDay = remember { LocalDate.now().toEpochDay() }
    val isOverdue = remember(occurrence, todayEpochDay) { occurrence.isOverdue(todayEpochDay) }
    val remainingCents = (occurrence.expectedAmountCents - occurrence.paidAmountCents).coerceAtLeast(0L)
    val defaultAmountCents = if (remainingCents > 0L) remainingCents else occurrence.expectedAmountCents

    var amountText by remember(occurrence.id) {
        mutableStateOf(String.format(Locale.US, "%.2f", defaultAmountCents / 100.0))
    }
    var lateFeeText by remember(occurrence.id, isOverdue, defaultLateFeeCents) {
        mutableStateOf(
            if (!isIncome && isOverdue && defaultLateFeeCents > 0L) {
                String.format(Locale.US, "%.2f", defaultLateFeeCents / 100.0)
            } else ""
        )
    }
    var paidOnEpochDay by remember(occurrence.id) { mutableLongStateOf(todayEpochDay) }
    var isBilled by remember(occurrence.id) { mutableStateOf(false) }
    var notes by remember(occurrence.id) { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }

    val txType = if (isIncome) TransactionType.INCOME else TransactionType.EXPENSE
    val activeMethods = remember(paymentMethods, txType) {
        paymentMethods
            .filter { it.isActive }
            .sortedForTransactionType(txType)
    }
    var selectedMethodId by remember(occurrence.id, activeMethods) {
        mutableStateOf(activeMethods.firstOrNull()?.id ?: "")
    }
    LaunchedEffect(activeMethods) {
        if (activeMethods.none { it.id == selectedMethodId }) {
            selectedMethodId = activeMethods.firstOrNull()?.id ?: ""
        }
    }

    val parsedCents = FinanceRules.parseAmountToCents(amountText)
    val parsedLateFeeCents = if (lateFeeText.isBlank()) {
        0L
    } else {
        FinanceRules.parseAmountToCents(lateFeeText)
    }
    val lateFeeValid = isIncome || parsedLateFeeCents != null
    val canConfirm = parsedCents != null && parsedCents > 0L && lateFeeValid && selectedMethodId.isNotEmpty()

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
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (isIncome) "Confirmar ingreso" else "Registrar gasto",
                style = MaterialTheme.typography.titleLarge,
                color = FinanceTheme.colors.textPrimary
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(FinanceTheme.colors.surfaceElevated)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "${occurrence.titleSnapshot} · ${occurrence.periodKey}",
                    style = MaterialTheme.typography.titleMedium,
                    color = FinanceTheme.colors.textPrimary
                )
                Text(
                    text = if (isIncome) {
                        "Esperado: ${currency.formatCents(occurrence.expectedAmountCents)} · Recibido: ${currency.formatCents(occurrence.paidAmountCents)}"
                    } else {
                        "Esperado: ${currency.formatCents(occurrence.expectedAmountCents)} · Pagado: ${currency.formatCents(occurrence.paidAmountCents)}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = FinanceTheme.colors.textMuted
                )
                if (remainingCents > 0L) {
                    Text(
                        text = "Saldo pendiente: ${currency.formatCents(remainingCents)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isOverdue && !isIncome) FinanceTheme.colors.negative else FinanceTheme.colors.pending
                    )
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
                        text = "Como Editor, este registro quedará pendiente de aprobación por un Admin.",
                        style = MaterialTheme.typography.labelMedium,
                        color = FinanceTheme.colors.pending
                    )
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { input ->
                    if (input.isEmpty() || Regex("^\\d*[.,]?\\d{0,2}$").matches(input)) {
                        amountText = input
                    }
                },
                label = {
                    Text(if (isIncome) "Importe recibido (${currency.symbol})" else "Importe del gasto (${currency.symbol})")
                },
                prefix = {
                    Text(
                        text = "${currency.symbol} ",
                        fontWeight = FontWeight.SemiBold,
                        color = FinanceTheme.colors.textPrimary
                    )
                },
                supportingText = {
                    if (parsedCents != null && remainingCents > 0L) {
                        val hint = when {
                            parsedCents < remainingCents -> "Se registrará como abono parcial."
                            parsedCents > remainingCents -> "Importe superior al esperado (se guardará el monto real)."
                            else -> "Completa el total del compromiso."
                        }
                        Text(hint)
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = FinanceTheme.inputShape,
                colors = FinanceTheme.outlinedTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            // Casilla de mora por atraso (solo para gastos)
            if (!isIncome) {
                OutlinedTextField(
                    value = lateFeeText,
                    onValueChange = { input ->
                        if (input.isEmpty() || Regex("^\\d*[.,]?\\d{0,2}$").matches(input)) {
                            lateFeeText = input
                        }
                    },
                    label = { Text("Mora por atraso (opcional)") },
                    placeholder = { Text("0.00") },
                    prefix = {
                        Text(
                            text = "${currency.symbol} ",
                            fontWeight = FontWeight.SemiBold,
                            color = FinanceTheme.colors.textPrimary
                        )
                    },
                    supportingText = {
                        val fee = parsedLateFeeCents ?: 0L
                        val total = (parsedCents ?: 0L) + fee
                        if (fee > 0L && parsedCents != null) {
                            Text("Total a registrar en gastos: ${currency.formatCents(total)}")
                        } else if (isOverdue) {
                            Text("Esta obligación está vencida. Si hubo recargo por mora, ingrésalo aquí.")
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = FinanceTheme.inputShape,
                    colors = FinanceTheme.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Fecha efectiva
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = paidOnEpochDay == todayEpochDay,
                    onClick = { paidOnEpochDay = todayEpochDay },
                    label = { Text("Hoy") }
                )
                FilterChip(
                    selected = paidOnEpochDay == todayEpochDay - 1L,
                    onClick = { paidOnEpochDay = todayEpochDay - 1L },
                    label = { Text("Ayer") }
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = FinanceTheme.inputShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = LocalDate.ofEpochDay(paidOnEpochDay).format(paymentDateFormatter),
                        maxLines = 1
                    )
                }
            }

            // Método de pago / recepción
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (isIncome) "Método de recepción" else "Método de pago",
                    style = MaterialTheme.typography.labelLarge,
                    color = FinanceTheme.colors.textMuted
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    activeMethods.forEach { pm ->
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

            if (!isIncome) {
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
                singleLine = true,
                shape = FinanceTheme.inputShape,
                colors = FinanceTheme.outlinedTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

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
                        val lateFee = if (isIncome) 0L else (parsedLateFeeCents ?: 0L)
                        onConfirmPayment(cents, lateFee, paidOnEpochDay, selectedMethodId, !isIncome && isBilled, notes.trim())
                    },
                    enabled = canConfirm,
                    colors = FinanceTheme.filledButtonColors(),
                    border = FinanceTheme.filledButtonBorder(),
                    shape = FinanceTheme.inputShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (isIncome) "Confirmar ingreso" else "Registrar gasto")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showDatePicker) {
        val initMillis = LocalDate.ofEpochDay(paidOnEpochDay)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val state = rememberDatePickerState(initialSelectedDateMillis = initMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            paidOnEpochDay = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                                .toEpochDay()
                        }
                        showDatePicker = false
                    }
                ) { Text("Aceptar") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancelar") }
            }
        ) { DatePicker(state = state) }
    }
}
