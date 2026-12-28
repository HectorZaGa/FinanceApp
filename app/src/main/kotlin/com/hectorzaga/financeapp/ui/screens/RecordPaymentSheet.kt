package com.hectorzaga.financeapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.hectorzaga.financeapp.domain.model.WorkspaceRole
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
    currency: CurrencyCode,
    paymentMethods: List<PaymentMethod>,
    actorRole: WorkspaceRole,
    onDismiss: () -> Unit,
    onConfirmPayment: (
        amountCents: Long,
        paidOnEpochDay: Long,
        paymentMethodId: String,
        notes: String
    ) -> Unit
) {
    val todayEpochDay = remember { LocalDate.now().toEpochDay() }
    val remainingCents = (occurrence.expectedAmountCents - occurrence.paidAmountCents).coerceAtLeast(0L)
    val defaultAmountCents = if (remainingCents > 0L) remainingCents else occurrence.expectedAmountCents

    var amountText by remember(occurrence.id) {
        mutableStateOf(String.format(Locale.US, "%.2f", defaultAmountCents / 100.0))
    }
    var paidOnEpochDay by remember(occurrence.id) { mutableLongStateOf(todayEpochDay) }
    var notes by remember(occurrence.id) { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }

    val activeMethods = remember(paymentMethods) { paymentMethods.filter { it.isActive } }
    var selectedMethodId by remember { mutableStateOf(activeMethods.firstOrNull()?.id ?: "") }
    LaunchedEffect(activeMethods) {
        if (activeMethods.none { it.id == selectedMethodId }) {
            selectedMethodId = activeMethods.firstOrNull()?.id ?: ""
        }
    }

    val parsedCents = FinanceRules.parseAmountToCents(amountText)
    val canConfirm = parsedCents != null && parsedCents > 0L && selectedMethodId.isNotEmpty()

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
                text = "Registrar pago",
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
                    text = "Esperado: ${currency.formatCents(occurrence.expectedAmountCents)} · Pagado: ${currency.formatCents(occurrence.paidAmountCents)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = FinanceTheme.colors.textMuted
                )
                if (remainingCents > 0L) {
                    Text(
                        text = "Saldo pendiente: ${currency.formatCents(remainingCents)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = FinanceTheme.colors.pending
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
                        text = "Como Editor, este pago quedará pendiente de aprobación por un Admin antes de marcar la obligación como pagada.",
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
                label = { Text("Importe pagado (${currency.symbol})") },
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
                            parsedCents < remainingCents -> "Se registrará como pago parcial."
                            parsedCents > remainingCents -> "Pago superior al saldo esperado (se guardará el importe real)."
                            else -> "Completa el pago total de la obligación."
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

            // Fecha efectiva del pago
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

            // Método de pago
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Método de pago",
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
                        onConfirmPayment(cents, paidOnEpochDay, selectedMethodId, notes.trim())
                    },
                    enabled = canConfirm,
                    colors = FinanceTheme.filledButtonColors(),
                    border = FinanceTheme.filledButtonBorder(),
                    shape = FinanceTheme.inputShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Confirmar pago")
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
