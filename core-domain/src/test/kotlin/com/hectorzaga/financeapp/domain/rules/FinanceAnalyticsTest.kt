// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.domain.rules

import com.hectorzaga.financeapp.domain.model.ApprovalStatus
import com.hectorzaga.financeapp.domain.model.Category
import com.hectorzaga.financeapp.domain.model.CurrencyCode
import com.hectorzaga.financeapp.domain.model.OccurrenceStatus
import com.hectorzaga.financeapp.domain.model.PaymentMethod
import com.hectorzaga.financeapp.domain.model.RecurringOccurrence
import com.hectorzaga.financeapp.domain.model.Transaction
import com.hectorzaga.financeapp.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class FinanceAnalyticsTest {

    private val catSalary = Category("c-inc", "ws", "Salario", "", "work", "#22C55E", TransactionType.INCOME)
    private val catFood = Category("c-food", "ws", "Alimentación", "", "restaurant", "#F59E0B", TransactionType.EXPENSE)
    private val catServices = Category("c-srv", "ws", "Servicios", "", "bolt", "#06B6D4", TransactionType.EXPENSE)
    private val pmCash = PaymentMethod("pm-1", "ws", "Efectivo", "payments")

    private fun tx(
        id: String,
        type: TransactionType,
        cents: Long,
        date: LocalDate,
        catId: String,
        status: ApprovalStatus = ApprovalStatus.APPROVED
    ) = Transaction(
        id = id,
        workspaceId = "ws",
        type = type,
        description = "Tx $id",
        amountCents = cents,
        occurredOnEpochDay = date.toEpochDay(),
        categoryId = catId,
        paymentMethodId = pmCash.id,
        createdBy = "u-1",
        createdByName = "Admin",
        approvalStatus = status,
        createdAtMillis = 1L,
        updatedAtMillis = 1L
    )

    @Test
    fun `dashboard ignores unapproved transactions and computes pending and overdue recurring`() {
        val dec = YearMonth.of(2026, 12)
        val txs = listOf(
            tx("1", TransactionType.INCOME, 520000L, LocalDate.of(2026, 12, 1), catSalary.id),
            tx("2", TransactionType.EXPENSE, 215000L, LocalDate.of(2026, 12, 5), catFood.id),
            // Pendiente de aprobación: NO debe sumar al balance
            tx("3", TransactionType.EXPENSE, 99900L, LocalDate.of(2026, 12, 6), catFood.id, ApprovalStatus.PENDING_APPROVAL)
        )
        val occs = listOf(
            RecurringOccurrence(
                id = "o1",
                workspaceId = "ws",
                templateId = "t1",
                periodKey = "2026-12",
                titleSnapshot = "Internet",
                expectedAmountCents = 10000L,
                paidAmountCents = 0L,
                dueDateEpochDay = LocalDate.of(2026, 12, 10).toEpochDay(),
                categoryId = catServices.id,
                status = OccurrenceStatus.PENDING,
                createdAtMillis = 1L,
                updatedAtMillis = 1L
            ),
            RecurringOccurrence(
                id = "o2",
                workspaceId = "ws",
                templateId = "t2",
                periodKey = "2026-12",
                titleSnapshot = "Luz",
                expectedAmountCents = 8000L,
                paidAmountCents = 3000L,
                dueDateEpochDay = LocalDate.of(2026, 12, 29).toEpochDay(),
                categoryId = catServices.id,
                status = OccurrenceStatus.PARTIAL,
                createdAtMillis = 1L,
                updatedAtMillis = 1L
            )
        )

        val summary = FinanceAnalytics.computeDashboardSummary(
            month = dec,
            transactions = txs,
            occurrences = occs,
            categories = listOf(catSalary, catFood, catServices),
            todayEpochDay = LocalDate.of(2026, 12, 20).toEpochDay()
        )

        assertEquals(520000L, summary.incomeCents)
        assertEquals(215000L, summary.paidExpenseCents)
        // 215,000 pagados + 15,000 recurrentes pendientes = 230,000 gastos comprometidos
        assertEquals(230000L, summary.committedExpenseCents)
        assertEquals(290000L, summary.netBalanceCents)
        assertEquals(15000L, summary.pendingRecurringCents)
        assertEquals(10000L, summary.overdueRecurringCents)
        assertEquals(1, summary.overdueCount)
        assertEquals(6, summary.monthlyEvolution.size)
        assertEquals(dec, summary.monthlyEvolution.first().yearMonth)
        assertEquals(YearMonth.of(2026, 7), summary.monthlyEvolution.last().yearMonth)
    }

    @Test
    fun `period analytics computes savings rate and comparison with previous period`() {
        val decRange = FinanceAnalytics.computeDateRange(StatsPeriodType.MONTH, YearMonth.of(2026, 12))
        val txs = listOf(
            // Noviembre (período anterior)
            tx("p1", TransactionType.INCOME, 400000L, LocalDate.of(2026, 11, 10), catSalary.id),
            tx("p2", TransactionType.EXPENSE, 200000L, LocalDate.of(2026, 11, 15), catFood.id),
            // Diciembre (período actual)
            tx("c1", TransactionType.INCOME, 500000L, LocalDate.of(2026, 12, 10), catSalary.id),
            tx("c2", TransactionType.EXPENSE, 250000L, LocalDate.of(2026, 12, 12), catFood.id)
        )

        val analytics = FinanceAnalytics.computePeriodAnalytics(
            range = decRange,
            transactions = txs,
            occurrences = emptyList(),
            categories = listOf(catSalary, catFood)
        )

        assertEquals(500000L, analytics.totalIncomeCents)
        assertEquals(250000L, analytics.totalExpenseCents)
        assertEquals(250000L, analytics.netBalanceCents)
        assertEquals(50f, analytics.savingsRatePercent ?: 0f, 0.1f)
        assertEquals(25f, analytics.comparison.incomeDeltaPercent ?: 0f, 0.1f)
        assertEquals(25f, analytics.comparison.expenseDeltaPercent ?: 0f, 0.1f)
    }

    @Test
    fun `csv exporter escapes commas and quotes properly`() {
        val sample = tx("1", TransactionType.EXPENSE, 1250L, LocalDate.of(2026, 12, 28), catFood.id)
            .copy(description = "Almuerzo, \"ejecutivo\"", notes = "Con bebida")
        val csv = CsvExporter.exportTransactionsCsv(
            transactions = listOf(sample),
            currency = CurrencyCode.PEN,
            categoriesById = mapOf(catFood.id to catFood),
            methodsById = mapOf(pmCash.id to pmCash)
        )
        assertTrue(csv.contains("\"Almuerzo, \"\"ejecutivo\"\"\""))
        assertTrue(csv.contains("PEN,12.50"))
    }
}
