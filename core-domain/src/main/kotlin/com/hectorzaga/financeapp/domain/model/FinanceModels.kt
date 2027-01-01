// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.domain.model

import kotlinx.serialization.Serializable
import java.util.Locale
import kotlin.math.abs

@Serializable
enum class CurrencyCode(
    val symbol: String,
    val displayName: String
) {
    PEN("S/", "Sol peruano (PEN)"),
    USD("$", "Dólar estadounidense (USD)"),
    EUR("€", "Euro (EUR)"),
    MXN("$", "Peso mexicano (MXN)"),
    COP("$", "Peso colombiano (COP)"),
    CLP("$", "Peso chileno (CLP)");

    fun formatCents(amountCents: Long, showSign: Boolean = false): String {
        val isNegative = amountCents < 0L
        val absCents = abs(amountCents)
        val whole = absCents / 100L
        val decimals = absCents % 100L
        val formattedWhole = String.format(Locale.US, "%,d", whole)
        val prefix = when {
            isNegative -> "-"
            showSign && amountCents > 0L -> "+"
            else -> ""
        }
        return "$prefix$symbol $formattedWhole.${String.format(Locale.US, "%02d", decimals)}"
    }
}

@Serializable
enum class WorkspaceRole {
    ADMIN,
    EDITOR,
    VIEWER;

    val canCreateRecords: Boolean
        get() = this == ADMIN || this == EDITOR

    val requiresAdminApproval: Boolean
        get() = this == EDITOR

    val canApproveRecords: Boolean
        get() = this == ADMIN

    val canManageWorkspace: Boolean
        get() = this == ADMIN
}

@Serializable
enum class ApprovalStatus {
    APPROVED,
    PENDING_APPROVAL,
    REJECTED
}

@Serializable
enum class TransactionType {
    INCOME,
    EXPENSE
}

@Serializable
enum class RecurringFrequency(val label: String) {
    WEEKLY("Semanal"),
    BIWEEKLY("Quincenal"),
    MONTHLY("Mensual"),
    BIMONTHLY("Bimestral"),
    QUARTERLY("Trimestral"),
    SEMIANNUAL("Semestral"),
    ANNUAL("Anual"),
    CUSTOM("Personalizada")
}

@Serializable
enum class OccurrenceStatus {
    PENDING,
    PARTIAL,
    PAID,
    CANCELLED
}

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

@Serializable
data class LocalUserProfile(
    val userId: String,
    val displayName: String,
    val avatarIconKey: String = "person"
)

@Serializable
data class AppThemePreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val pureBlackBackground: Boolean = false,
    val dynamicColors: Boolean = false,
    val accentHex: String = "#3B82F6",
    val adaptiveAccentContrast: Boolean = true,
    val recentColors: List<String> = emptyList(),
    val language: String = "system"
)

@Serializable
data class ReminderRule(
    val id: String,
    val daysBefore: Int,
    val hour: Int = 9,
    val minute: Int = 0,
    val enabled: Boolean = true,
    val ringAlarm: Boolean = false
)

@Serializable
data class NotificationPreferences(
    val enabled: Boolean = true,
    val expenseReminders: List<ReminderRule> = defaultExpenseReminders(),
    val incomeReminders: List<ReminderRule> = defaultIncomeReminders(),
    val notifyOverdueExpenses: Boolean = true,
    val notifyOverdueIncomes: Boolean = true
) {
    companion object {
        fun defaultExpenseReminders(): List<ReminderRule> = listOf(
            ReminderRule(id = "exp_7d", daysBefore = 7, hour = 9, minute = 0),
            ReminderRule(id = "exp_2d", daysBefore = 2, hour = 9, minute = 0),
            ReminderRule(id = "exp_1d", daysBefore = 1, hour = 9, minute = 0),
            ReminderRule(id = "exp_0d", daysBefore = 0, hour = 9, minute = 0)
        )

        fun defaultIncomeReminders(): List<ReminderRule> = listOf(
            ReminderRule(id = "inc_1d", daysBefore = 1, hour = 9, minute = 0),
            ReminderRule(id = "inc_0d", daysBefore = 0, hour = 9, minute = 0)
        )
    }
}

@Serializable
data class Workspace(
    val id: String,
    val name: String,
    val currency: CurrencyCode = CurrencyCode.PEN,
    val isShared: Boolean = false,
    val inviteCode: String? = null,
    val createdBy: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Serializable
data class WorkspacePeriod(
    val workspaceId: String,
    val year: Int,
    val month: Int,
    val createdAtMillis: Long
) {
    val periodKey: String
        get() = String.format(Locale.US, "%04d-%02d", year, month)
}

@Serializable
data class WorkspaceMember(
    val workspaceId: String,
    val userId: String,
    val displayName: String,
    val role: WorkspaceRole,
    val joinedAtMillis: Long,
    val avatarIconKey: String = "person"
)

@Serializable
data class Category(
    val id: String,
    val workspaceId: String,
    val name: String,
    val description: String = "",
    val iconKey: String,
    val colorHex: String,
    val type: TransactionType,
    val isActive: Boolean = true
)

@Serializable
data class PaymentMethod(
    val id: String,
    val workspaceId: String,
    val name: String,
    val iconKey: String,
    val isActive: Boolean = true
)

fun List<PaymentMethod>.sortedForTransactionType(type: TransactionType): List<PaymentMethod> {
    fun rank(pm: PaymentMethod): Int {
        val n = pm.name.lowercase(Locale.ROOT)
            .replace("á", "a")
            .replace("é", "e")
            .replace("í", "i")
            .replace("ó", "o")
            .replace("ú", "u")
        val isCash = "efectivo" in n || "cash" in n
        val isYape = "yape" in n || "plin" in n
        val isDebit = "debito" in n || "debit" in n
        val isTransfer = "transfer" in n
        val isCredit = "credito" in n || "credit" in n
        return if (type == TransactionType.INCOME) {
            when {
                isTransfer -> 0
                isCash -> 1
                isYape -> 2
                isDebit -> 3
                isCredit -> 4
                else -> 99
            }
        } else {
            when {
                isCash -> 0
                isYape -> 1
                isDebit -> 2
                isTransfer -> 3
                isCredit -> 4
                else -> 99
            }
        }
    }
    return sortedWith(compareBy<PaymentMethod> { rank(it) }.thenBy { it.name.lowercase(Locale.ROOT) })
}

@Serializable
data class Transaction(
    val id: String,
    val workspaceId: String,
    val type: TransactionType,
    val description: String,
    val amountCents: Long,
    val occurredOnEpochDay: Long,
    val categoryId: String,
    val paymentMethodId: String,
    val isBilled: Boolean = false,
    val notes: String = "",
    val recurringOccurrenceId: String? = null,
    val createdBy: String,
    val createdByName: String,
    val approvalStatus: ApprovalStatus = ApprovalStatus.APPROVED,
    val reviewedBy: String? = null,
    val reviewedAtMillis: Long? = null,
    val rejectionReason: String? = null,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Serializable
data class RecurringTemplate(
    val id: String,
    val workspaceId: String,
    val type: TransactionType = TransactionType.EXPENSE,
    val name: String,
    val description: String = "",
    val expectedAmountCents: Long,
    val categoryId: String,
    val frequency: RecurringFrequency = RecurringFrequency.MONTHLY,
    val customIntervalDays: Int? = null,
    val startDateEpochDay: Long,
    val endDateEpochDay: Long? = null,
    val dueDayOfMonth: Int,
    val secondDueDayOfMonth: Int? = null,
    val lateFeeCents: Long = 0L,
    val responsibleUserId: String? = null,
    val isActive: Boolean = true,
    val notes: String = "",
    val createdBy: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Serializable
data class RecurringOccurrence(
    val id: String,
    val workspaceId: String,
    val templateId: String,
    val periodKey: String,
    val titleSnapshot: String,
    val expectedAmountCents: Long,
    val paidAmountCents: Long = 0L,
    val dueDateEpochDay: Long,
    val categoryId: String,
    val responsibleUserId: String? = null,
    val status: OccurrenceStatus = OccurrenceStatus.PENDING,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun isOverdue(todayEpochDay: Long): Boolean =
        (status == OccurrenceStatus.PENDING || status == OccurrenceStatus.PARTIAL) &&
            dueDateEpochDay < todayEpochDay
}

@Serializable
data class OccurrencePayment(
    val id: String,
    val workspaceId: String,
    val occurrenceId: String,
    val transactionId: String,
    val amountCents: Long,
    val lateFeeCents: Long = 0L,
    val paidOnEpochDay: Long,
    val paymentMethodId: String,
    val notes: String = "",
    val createdBy: String,
    val approvalStatus: ApprovalStatus = ApprovalStatus.APPROVED,
    val createdAtMillis: Long
)

@Serializable
data class ActivityLog(
    val id: String,
    val workspaceId: String,
    val actorId: String,
    val actorName: String,
    val entityType: String,
    val entityId: String,
    val action: String,
    val summary: String,
    val createdAtMillis: Long
)
