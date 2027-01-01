// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.domain.rules

import com.hectorzaga.financeapp.domain.model.ApprovalStatus
import com.hectorzaga.financeapp.domain.model.CurrencyCode
import com.hectorzaga.financeapp.domain.model.OccurrenceStatus
import com.hectorzaga.financeapp.domain.model.Transaction
import com.hectorzaga.financeapp.domain.model.TransactionType
import com.hectorzaga.financeapp.domain.model.WorkspaceRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FinanceRulesTest {

    private fun sampleTx(
        createdBy: String = "editor-1",
        status: ApprovalStatus = ApprovalStatus.PENDING_APPROVAL,
        recurringOccurrenceId: String? = null
    ) = Transaction(
        id = "tx-1",
        workspaceId = "ws-1",
        type = TransactionType.EXPENSE,
        description = "Almuerzo",
        amountCents = 2500L,
        occurredOnEpochDay = 20000L,
        categoryId = "cat-1",
        paymentMethodId = "pm-1",
        recurringOccurrenceId = recurringOccurrenceId,
        createdBy = createdBy,
        createdByName = "Editor",
        approvalStatus = status,
        createdAtMillis = 1L,
        updatedAtMillis = 1L
    )

    @Test
    fun `admin creates approved records and editor creates pending approval`() {
        assertEquals(ApprovalStatus.APPROVED, FinanceRules.resolveInitialApprovalStatus(WorkspaceRole.ADMIN))
        assertEquals(ApprovalStatus.PENDING_APPROVAL, FinanceRules.resolveInitialApprovalStatus(WorkspaceRole.EDITOR))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `viewer cannot create records`() {
        FinanceRules.resolveInitialApprovalStatus(WorkspaceRole.VIEWER)
    }

    @Test
    fun `editor can edit or delete only own non-approved transactions`() {
        val ownPending = sampleTx(createdBy = "editor-1", status = ApprovalStatus.PENDING_APPROVAL)
        val ownRejected = sampleTx(createdBy = "editor-1", status = ApprovalStatus.REJECTED)
        val ownApproved = sampleTx(createdBy = "editor-1", status = ApprovalStatus.APPROVED)
        val otherPending = sampleTx(createdBy = "editor-2", status = ApprovalStatus.PENDING_APPROVAL)

        assertTrue(FinanceRules.canEditTransaction(ownPending, "editor-1", WorkspaceRole.EDITOR))
        assertTrue(FinanceRules.canEditTransaction(ownRejected, "editor-1", WorkspaceRole.EDITOR))
        assertFalse(FinanceRules.canEditTransaction(ownApproved, "editor-1", WorkspaceRole.EDITOR))
        assertFalse(FinanceRules.canEditTransaction(otherPending, "editor-1", WorkspaceRole.EDITOR))

        assertTrue(FinanceRules.canDeleteTransaction(ownPending, "editor-1", WorkspaceRole.EDITOR))
        assertFalse(FinanceRules.canDeleteTransaction(ownApproved, "editor-1", WorkspaceRole.EDITOR))
        assertFalse(FinanceRules.canEditTransaction(ownPending, "viewer-1", WorkspaceRole.VIEWER))
    }

    @Test
    fun `only admin can review pending transactions`() {
        val pending = sampleTx(status = ApprovalStatus.PENDING_APPROVAL)
        val approved = sampleTx(status = ApprovalStatus.APPROVED)

        assertTrue(FinanceRules.canReviewTransaction(pending, WorkspaceRole.ADMIN))
        assertFalse(FinanceRules.canReviewTransaction(pending, WorkspaceRole.EDITOR))
        assertFalse(FinanceRules.canReviewTransaction(pending, WorkspaceRole.VIEWER))
        assertFalse(FinanceRules.canReviewTransaction(approved, WorkspaceRole.ADMIN))
    }

    @Test
    fun `due date clamps 31 to end of february in leap and non-leap years`() {
        assertEquals(LocalDate.of(2026, 2, 28), FinanceRules.computeDueDateForMonth(2026, 2, 31))
        assertEquals(LocalDate.of(2028, 2, 29), FinanceRules.computeDueDateForMonth(2028, 2, 31))
        assertEquals(LocalDate.of(2026, 4, 30), FinanceRules.computeDueDateForMonth(2026, 4, 31))
    }

    @Test
    fun `occurrence status handles pending partial paid and overpayment`() {
        assertEquals(
            OccurrenceStatus.PENDING,
            FinanceRules.resolveOccurrenceStatus(10000L, 0L, OccurrenceStatus.PENDING)
        )
        assertEquals(
            OccurrenceStatus.PARTIAL,
            FinanceRules.resolveOccurrenceStatus(10000L, 4500L, OccurrenceStatus.PENDING)
        )
        assertEquals(
            OccurrenceStatus.PAID,
            FinanceRules.resolveOccurrenceStatus(10000L, 10000L, OccurrenceStatus.PARTIAL)
        )
        assertEquals(
            OccurrenceStatus.PAID,
            FinanceRules.resolveOccurrenceStatus(10000L, 12500L, OccurrenceStatus.PARTIAL)
        )
    }

    @Test
    fun `currency formatting and decimal parsing work accurately`() {
        assertEquals("S/ 5,200.00", CurrencyCode.PEN.formatCents(520000L))
        assertEquals("+$ 120.50", CurrencyCode.USD.formatCents(12050L, showSign = true))
        assertEquals(10050L, FinanceRules.parseAmountToCents("100.5"))
        assertEquals(10000L, FinanceRules.parseAmountToCents("100"))
        assertNull(FinanceRules.parseAmountToCents("100.555"))
    }
}
