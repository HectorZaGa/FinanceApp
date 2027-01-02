// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.domain.rules

import com.hectorzaga.financeapp.domain.model.ApprovalStatus
import com.hectorzaga.financeapp.domain.model.Category
import com.hectorzaga.financeapp.domain.model.OccurrenceStatus
import com.hectorzaga.financeapp.domain.model.RecurringOccurrence
import com.hectorzaga.financeapp.domain.model.RecurringTemplate
import com.hectorzaga.financeapp.domain.model.Transaction
import com.hectorzaga.financeapp.domain.model.TransactionType
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.abs

enum class StatsPeriodType(val label: String) {
    MONTH("Mes"),
    QUARTER("Trimestre"),
    SEMESTER("Semestre"),
    YEAR("Año"),
    CUSTOM("Rango")
}

data class DateRange(
    val start: LocalDate,
    val end: LocalDate
) {
    val startEpochDay: Long get() = start.toEpochDay()
    val endEpochDay: Long get() = end.toEpochDay()
    val dayCount: Long get() = (ChronoUnit.DAYS.between(start, end) + 1L).coerceAtLeast(1L)
}

data class MonthlyPoint(
    val yearMonth: YearMonth,
    val incomeCents: Long,
    val expenseCents: Long
) {
    val netBalanceCents: Long get() = incomeCents - expenseCents
}

data class CategoryBreakdownItem(
    val categoryId: String,
    val categoryName: String,
    val colorHex: String,
    val iconKey: String,
    val amountCents: Long,
    val sharePercent: Float
)

data class DashboardSummary(
    val month: YearMonth,
    val incomeCents: Long,
    val realIncomeCents: Long,
    val pendingRecurringIncomeCents: Long,
    val paidExpenseCents: Long,
    val committedExpenseCents: Long,
    val netBalanceCents: Long,
    val pendingRecurringCents: Long,
    val overdueRecurringCents: Long,
    val estimatedLateFeesCents: Long,
    val totalRecurringExpectedCents: Long,
    val overdueCount: Int,
    val monthlyEvolution: List<MonthlyPoint>,
    val expenseByCategory: List<CategoryBreakdownItem>,
    val recentTransactions: List<Transaction>,
    val upcomingOccurrences: List<RecurringOccurrence>,
    val previousMonthIncomeCents: Long,
    val previousMonthExpenseCents: Long
)

data class PeriodComparison(
    val previousRange: DateRange,
    val previousIncomeCents: Long,
    val previousExpenseCents: Long,
    val previousBalanceCents: Long,
    val incomeDeltaPercent: Float?,
    val expenseDeltaPercent: Float?,
    val balanceDeltaCents: Long
)

data class PeriodAnalytics(
    val range: DateRange,
    val totalIncomeCents: Long,
    val totalExpenseCents: Long,
    val netBalanceCents: Long,
    val savingsRatePercent: Float?,
    val averageMonthlyExpenseCents: Long,
    val averageDailyExpenseCents: Long,
    val pendingObligationsCents: Long,
    val pendingObligationsCount: Int,
    val monthlySeries: List<MonthlyPoint>,
    val topExpenseCategories: List<CategoryBreakdownItem>,
    val comparison: PeriodComparison,
    val approvedTransactionCount: Int
)

object FinanceAnalytics {

    fun computeDateRange(
        periodType: StatsPeriodType,
        anchorMonth: YearMonth,
        customStart: LocalDate? = null,
        customEnd: LocalDate? = null
    ): DateRange = when (periodType) {
        StatsPeriodType.MONTH -> DateRange(anchorMonth.atDay(1), anchorMonth.atEndOfMonth())
        StatsPeriodType.QUARTER -> {
            val startMonth = anchorMonth.minusMonths(2)
            DateRange(startMonth.atDay(1), anchorMonth.atEndOfMonth())
        }
        StatsPeriodType.SEMESTER -> {
            val startMonth = anchorMonth.minusMonths(5)
            DateRange(startMonth.atDay(1), anchorMonth.atEndOfMonth())
        }
        StatsPeriodType.YEAR -> {
            DateRange(LocalDate.of(anchorMonth.year, 1, 1), LocalDate.of(anchorMonth.year, 12, 31))
        }
        StatsPeriodType.CUSTOM -> {
            val s = customStart ?: anchorMonth.atDay(1)
            val e = customEnd ?: anchorMonth.atEndOfMonth()
            if (e.isBefore(s)) DateRange(e, s) else DateRange(s, e)
        }
    }

    fun shiftAnchorMonth(periodType: StatsPeriodType, anchorMonth: YearMonth, step: Long): YearMonth =
        when (periodType) {
            StatsPeriodType.MONTH -> anchorMonth.plusMonths(step)
            StatsPeriodType.QUARTER -> anchorMonth.plusMonths(step * 3)
            StatsPeriodType.SEMESTER -> anchorMonth.plusMonths(step * 6)
            StatsPeriodType.YEAR -> anchorMonth.plusYears(step)
            StatsPeriodType.CUSTOM -> anchorMonth.plusMonths(step)
        }

    fun computeDashboardSummary(
        month: YearMonth,
        transactions: List<Transaction>,
        occurrences: List<RecurringOccurrence>,
        categories: List<Category>,
        todayEpochDay: Long,
        templates: List<RecurringTemplate> = emptyList(),
        filterAuthorId: String? = null,
        filterCategoryId: String? = null
    ): DashboardSummary {
        val monthStart = month.atDay(1).toEpochDay()
        val monthEnd = month.atEndOfMonth().toEpochDay()
        val templatesById = templates.associateBy { it.id }

        val approvedFiltered = transactions.filter { tx ->
            tx.approvalStatus == ApprovalStatus.APPROVED &&
                (filterAuthorId == null || tx.createdBy == filterAuthorId) &&
                (filterCategoryId == null || tx.categoryId == filterCategoryId)
        }

        val monthTx = approvedFiltered.filter { it.occurredOnEpochDay in monthStart..monthEnd }
        val realIncomeCents = monthTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amountCents }
        val paidExpenseCents = monthTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountCents }

        val prevMonth = month.minusMonths(1)
        val prevStart = prevMonth.atDay(1).toEpochDay()
        val prevEnd = prevMonth.atEndOfMonth().toEpochDay()
        val prevTx = approvedFiltered.filter { it.occurredOnEpochDay in prevStart..prevEnd }
        val prevIncome = prevTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amountCents }
        val prevExpense = prevTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountCents }

        val filteredOccurrences = occurrences.filter { occ ->
            occ.status != OccurrenceStatus.CANCELLED &&
                (filterAuthorId == null || occ.responsibleUserId == filterAuthorId) &&
                (filterCategoryId == null || occ.categoryId == filterCategoryId)
        }
        val monthOccurrences = filteredOccurrences.filter { it.dueDateEpochDay in monthStart..monthEnd }

        val incomeMonthOccurrences = monthOccurrences.filter {
            templatesById[it.templateId]?.type == TransactionType.INCOME
        }
        val expenseMonthOccurrences = monthOccurrences.filter {
            templatesById[it.templateId]?.type != TransactionType.INCOME
        }

        val pendingRecurringIncomeCents = incomeMonthOccurrences.sumOf {
            (it.expectedAmountCents - it.paidAmountCents).coerceAtLeast(0L)
        }
        val totalRecurringExpectedCents = expenseMonthOccurrences.sumOf { it.expectedAmountCents }
        val pendingRecurringExpenseCents = expenseMonthOccurrences.sumOf {
            (it.expectedAmountCents - it.paidAmountCents).coerceAtLeast(0L)
        }
        val overdueExpenseOccurrences = expenseMonthOccurrences.filter { it.isOverdue(todayEpochDay) }
        val overdueRecurringCents = overdueExpenseOccurrences.sumOf {
            (it.expectedAmountCents - it.paidAmountCents).coerceAtLeast(0L)
        }
        val estimatedLateFeesCents = overdueExpenseOccurrences.sumOf { occ ->
            templatesById[occ.templateId]?.lateFeeCents?.coerceAtLeast(0L) ?: 0L
        }

        // Reflejo automático de fijos en el Resumen sin duplicar lo que ya se confirmó en transactions
        val totalIncomeCents = realIncomeCents + pendingRecurringIncomeCents
        val committedExpenseCents = paidExpenseCents + pendingRecurringExpenseCents

        val evolution = (0..5).map { offset ->
            val ym = month.minusMonths(offset.toLong())
            val s = ym.atDay(1).toEpochDay()
            val e = ym.atEndOfMonth().toEpochDay()
            val slice = approvedFiltered.filter { it.occurredOnEpochDay in s..e }
            val ymOccs = filteredOccurrences.filter { it.dueDateEpochDay in s..e }
            val ymPendingInc = ymOccs
                .filter { templatesById[it.templateId]?.type == TransactionType.INCOME }
                .sumOf { (it.expectedAmountCents - it.paidAmountCents).coerceAtLeast(0L) }
            val ymPendingExp = ymOccs
                .filter { templatesById[it.templateId]?.type != TransactionType.INCOME }
                .sumOf { (it.expectedAmountCents - it.paidAmountCents).coerceAtLeast(0L) }
            MonthlyPoint(
                yearMonth = ym,
                incomeCents = slice.filter { it.type == TransactionType.INCOME }.sumOf { it.amountCents } + ymPendingInc,
                expenseCents = slice.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountCents } + ymPendingExp
            )
        }

        val categoriesById = categories.associateBy { it.id }
        val expenseByCategory = buildCategoryBreakdown(
            expenses = monthTx.filter { it.type == TransactionType.EXPENSE },
            categoriesById = categoriesById
        )

        val recentTx = monthTx
            .sortedWith(compareByDescending<Transaction> { it.occurredOnEpochDay }.thenByDescending { it.createdAtMillis })
            .take(5)

        val upcoming = monthOccurrences
            .filter { it.status == OccurrenceStatus.PENDING || it.status == OccurrenceStatus.PARTIAL }
            .sortedBy { it.dueDateEpochDay }
            .take(5)

        return DashboardSummary(
            month = month,
            incomeCents = totalIncomeCents,
            realIncomeCents = realIncomeCents,
            pendingRecurringIncomeCents = pendingRecurringIncomeCents,
            paidExpenseCents = paidExpenseCents,
            committedExpenseCents = committedExpenseCents,
            netBalanceCents = totalIncomeCents - committedExpenseCents,
            pendingRecurringCents = pendingRecurringExpenseCents,
            overdueRecurringCents = overdueRecurringCents,
            estimatedLateFeesCents = estimatedLateFeesCents,
            totalRecurringExpectedCents = totalRecurringExpectedCents,
            overdueCount = overdueExpenseOccurrences.size,
            monthlyEvolution = evolution,
            expenseByCategory = expenseByCategory,
            recentTransactions = recentTx,
            upcomingOccurrences = upcoming,
            previousMonthIncomeCents = prevIncome,
            previousMonthExpenseCents = prevExpense
        )
    }

    fun computePeriodAnalytics(
        range: DateRange,
        transactions: List<Transaction>,
        occurrences: List<RecurringOccurrence>,
        categories: List<Category>
    ): PeriodAnalytics {
        val approvedTx = transactions.filter { it.approvalStatus == ApprovalStatus.APPROVED }
        val periodTx = approvedTx.filter { it.occurredOnEpochDay in range.startEpochDay..range.endEpochDay }

        val totalIncome = periodTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amountCents }
        val totalExpense = periodTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountCents }
        val netBalance = totalIncome - totalExpense
        val savingsRate = if (totalIncome > 0L) {
            ((netBalance.toFloat() / totalIncome.toFloat()) * 100f)
        } else {
            null
        }

        // Meses cubiertos por el rango
        val startYm = YearMonth.from(range.start)
        val endYm = YearMonth.from(range.end)
        val months = mutableListOf<YearMonth>()
        var cursor = startYm
        while (!cursor.isAfter(endYm)) {
            months += cursor
            cursor = cursor.plusMonths(1)
        }
        val monthCount = months.size.coerceAtLeast(1)

        val monthlySeries = months.map { ym ->
            val s = maxOf(ym.atDay(1).toEpochDay(), range.startEpochDay)
            val e = minOf(ym.atEndOfMonth().toEpochDay(), range.endEpochDay)
            val slice = periodTx.filter { it.occurredOnEpochDay in s..e }
            MonthlyPoint(
                yearMonth = ym,
                incomeCents = slice.filter { it.type == TransactionType.INCOME }.sumOf { it.amountCents },
                expenseCents = slice.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountCents }
            )
        }

        val pendingOccurrences = occurrences.filter { occ ->
            occ.status != OccurrenceStatus.CANCELLED &&
                occ.dueDateEpochDay in range.startEpochDay..range.endEpochDay &&
                (occ.expectedAmountCents - occ.paidAmountCents) > 0L
        }
        val pendingObligationsCents = pendingOccurrences.sumOf {
            (it.expectedAmountCents - it.paidAmountCents).coerceAtLeast(0L)
        }

        // Período anterior equivalente
        val prevEnd = range.start.minusDays(1)
        val prevStart = prevEnd.minusDays(range.dayCount - 1L)
        val prevRange = DateRange(prevStart, prevEnd)
        val prevTx = approvedTx.filter { it.occurredOnEpochDay in prevRange.startEpochDay..prevRange.endEpochDay }
        val prevIncome = prevTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amountCents }
        val prevExpense = prevTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountCents }
        val prevBalance = prevIncome - prevExpense

        val comparison = PeriodComparison(
            previousRange = prevRange,
            previousIncomeCents = prevIncome,
            previousExpenseCents = prevExpense,
            previousBalanceCents = prevBalance,
            incomeDeltaPercent = percentChange(prevIncome, totalIncome),
            expenseDeltaPercent = percentChange(prevExpense, totalExpense),
            balanceDeltaCents = netBalance - prevBalance
        )

        val categoriesById = categories.associateBy { it.id }
        val topCategories = buildCategoryBreakdown(
            expenses = periodTx.filter { it.type == TransactionType.EXPENSE },
            categoriesById = categoriesById
        )

        return PeriodAnalytics(
            range = range,
            totalIncomeCents = totalIncome,
            totalExpenseCents = totalExpense,
            netBalanceCents = netBalance,
            savingsRatePercent = savingsRate,
            averageMonthlyExpenseCents = totalExpense / monthCount,
            averageDailyExpenseCents = totalExpense / range.dayCount,
            pendingObligationsCents = pendingObligationsCents,
            pendingObligationsCount = pendingOccurrences.size,
            monthlySeries = monthlySeries,
            topExpenseCategories = topCategories,
            comparison = comparison,
            approvedTransactionCount = periodTx.size
        )
    }

    fun formatCompactAmount(amountCents: Long): String {
        val value = amountCents / 100.0
        val absVal = abs(value)
        return when {
            absVal >= 1_000_000.0 -> String.format(java.util.Locale.US, "%.1f M", value / 1_000_000.0)
            absVal >= 1_000.0 -> String.format(java.util.Locale.US, "%.1f K", value / 1_000.0)
            else -> String.format(java.util.Locale.US, "%.0f", value)
        }
    }

    private fun buildCategoryBreakdown(
        expenses: List<Transaction>,
        categoriesById: Map<String, Category>
    ): List<CategoryBreakdownItem> {
        val total = expenses.sumOf { it.amountCents }
        if (total <= 0L) return emptyList()

        return expenses
            .groupBy { it.categoryId }
            .map { (catId, txs) ->
                val sum = txs.sumOf { it.amountCents }
                val cat = categoriesById[catId]
                CategoryBreakdownItem(
                    categoryId = catId,
                    categoryName = cat?.name ?: "Sin categoría",
                    colorHex = cat?.colorHex ?: "#64748B",
                    iconKey = cat?.iconKey ?: "category",
                    amountCents = sum,
                    sharePercent = (sum.toFloat() / total.toFloat()) * 100f
                )
            }
            .sortedByDescending { it.amountCents }
    }

    private fun percentChange(previous: Long, current: Long): Float? {
        if (previous <= 0L) return null
        return ((current - previous).toFloat() / previous.toFloat()) * 100f
    }
}
