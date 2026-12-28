package com.hectorzaga.financeapp.domain.rules

import com.hectorzaga.financeapp.domain.model.ApprovalStatus
import com.hectorzaga.financeapp.domain.model.CurrencyCode
import com.hectorzaga.financeapp.domain.model.OccurrenceStatus
import com.hectorzaga.financeapp.domain.model.WorkspaceRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class FinanceRulesTest {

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
