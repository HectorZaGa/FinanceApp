// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.domain.rules

import com.hectorzaga.financeapp.domain.model.ApprovalStatus
import com.hectorzaga.financeapp.domain.model.OccurrenceStatus
import com.hectorzaga.financeapp.domain.model.Transaction
import com.hectorzaga.financeapp.domain.model.WorkspaceRole
import java.time.LocalDate
import java.time.YearMonth

object FinanceRules {

    fun requirePositiveAmountCents(amountCents: Long) {
        require(amountCents > 0L) { "El importe debe ser mayor a cero." }
    }

    fun resolveInitialApprovalStatus(role: WorkspaceRole): ApprovalStatus {
        require(role.canCreateRecords) { "El rol Lector no puede registrar movimientos." }
        return if (role.requiresAdminApproval) {
            ApprovalStatus.PENDING_APPROVAL
        } else {
            ApprovalStatus.APPROVED
        }
    }

    fun canEditTransaction(
        transaction: Transaction,
        actorId: String,
        actorRole: WorkspaceRole
    ): Boolean = when (actorRole) {
        WorkspaceRole.ADMIN -> true
        WorkspaceRole.EDITOR -> transaction.createdBy == actorId &&
            transaction.approvalStatus != ApprovalStatus.APPROVED
        WorkspaceRole.VIEWER -> false
    }

    fun canDeleteTransaction(
        transaction: Transaction,
        actorId: String,
        actorRole: WorkspaceRole
    ): Boolean = when (actorRole) {
        WorkspaceRole.ADMIN -> transaction.recurringOccurrenceId == null
        WorkspaceRole.EDITOR -> transaction.createdBy == actorId &&
            transaction.approvalStatus != ApprovalStatus.APPROVED &&
            transaction.recurringOccurrenceId == null
        WorkspaceRole.VIEWER -> false
    }

    fun canReviewTransaction(
        transaction: Transaction,
        actorRole: WorkspaceRole
    ): Boolean = actorRole.canApproveRecords && transaction.approvalStatus == ApprovalStatus.PENDING_APPROVAL

    fun resolveOccurrenceStatus(
        expectedAmountCents: Long,
        approvedPaidAmountCents: Long,
        currentStatus: OccurrenceStatus
    ): OccurrenceStatus {
        if (currentStatus == OccurrenceStatus.CANCELLED) return OccurrenceStatus.CANCELLED
        return when {
            approvedPaidAmountCents <= 0L -> OccurrenceStatus.PENDING
            approvedPaidAmountCents < expectedAmountCents -> OccurrenceStatus.PARTIAL
            else -> OccurrenceStatus.PAID
        }
    }

    /**
     * Ajusta de forma segura días de vencimiento 29, 30 o 31 al último día válido del mes.
     */
    fun computeDueDateForMonth(year: Int, month: Int, dueDay: Int): LocalDate {
        val ym = YearMonth.of(year, month)
        val clampedDay = dueDay.coerceIn(1, ym.lengthOfMonth())
        return ym.atDay(clampedDay)
    }

    fun parseAmountToCents(rawInput: String): Long? {
        val cleaned = rawInput.trim().replace(",", ".")
        if (cleaned.isEmpty()) return null
        val regex = Regex("^\\d+(\\.\\d{1,2})?$")
        if (!regex.matches(cleaned)) return null
        val parts = cleaned.split(".")
        val whole = parts[0].toLongOrNull() ?: return null
        val decimalPart = parts.getOrNull(1)?.padEnd(2, '0') ?: "00"
        val cents = decimalPart.toLongOrNull() ?: return null
        return whole * 100L + cents
    }
}
