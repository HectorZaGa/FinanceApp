// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.domain.rules

import com.hectorzaga.financeapp.domain.model.RecurringFrequency
import com.hectorzaga.financeapp.domain.model.RecurringTemplate
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

data class ScheduledOccurrenceSpec(
    val periodKey: String,
    val dueDateEpochDay: Long
)

object RecurringScheduler {

    /**
     * Calcula todas las obligaciones que corresponden a [template] dentro del mes [targetMonth],
     * respetando [RecurringTemplate.startDateEpochDay] y [RecurringTemplate.endDateEpochDay].
     */
    fun computeOccurrencesForMonth(
        template: RecurringTemplate,
        targetMonth: YearMonth
    ): List<ScheduledOccurrenceSpec> {
        if (!template.isActive) return emptyList()

        val startDate = LocalDate.ofEpochDay(template.startDateEpochDay)
        val endDate = template.endDateEpochDay?.let { LocalDate.ofEpochDay(it) }
        val monthStart = targetMonth.atDay(1)
        val monthEnd = targetMonth.atEndOfMonth()

        if (monthEnd.isBefore(startDate)) return emptyList()
        if (endDate != null && monthStart.isAfter(endDate)) return emptyList()

        return when (template.frequency) {
            RecurringFrequency.MONTHLY -> computeMonthInterval(template, startDate, endDate, targetMonth, 1)
            RecurringFrequency.BIMONTHLY -> computeMonthInterval(template, startDate, endDate, targetMonth, 2)
            RecurringFrequency.QUARTERLY -> computeMonthInterval(template, startDate, endDate, targetMonth, 3)
            RecurringFrequency.SEMIANNUAL -> computeMonthInterval(template, startDate, endDate, targetMonth, 6)
            RecurringFrequency.ANNUAL -> computeMonthInterval(template, startDate, endDate, targetMonth, 12)
            RecurringFrequency.WEEKLY -> computeDayInterval(startDate, endDate, monthStart, monthEnd, 7L)
            RecurringFrequency.BIWEEKLY -> {
                val secondDay = template.secondDueDayOfMonth
                if (secondDay != null) {
                    computeTwoDaysPerMonth(
                        day1 = template.dueDayOfMonth,
                        day2 = secondDay,
                        startDate = startDate,
                        endDate = endDate,
                        targetMonth = targetMonth
                    )
                } else {
                    computeDayInterval(startDate, endDate, monthStart, monthEnd, 14L)
                }
            }
            RecurringFrequency.CUSTOM -> {
                val interval = (template.customIntervalDays ?: 30).coerceAtLeast(1).toLong()
                computeDayInterval(startDate, endDate, monthStart, monthEnd, interval)
            }
        }
    }

    private fun computeTwoDaysPerMonth(
        day1: Int,
        day2: Int,
        startDate: LocalDate,
        endDate: LocalDate?,
        targetMonth: YearMonth
    ): List<ScheduledOccurrenceSpec> {
        val dates = listOf(day1, day2)
            .map { d -> FinanceRules.computeDueDateForMonth(targetMonth.year, targetMonth.monthValue, d) }
            .distinct()
            .sorted()
            .filter { d ->
                !d.isBefore(startDate) && (endDate == null || !d.isAfter(endDate))
            }
        return dates.map { d ->
            ScheduledOccurrenceSpec(
                periodKey = d.toString(),
                dueDateEpochDay = d.toEpochDay()
            )
        }
    }

    private fun computeMonthInterval(
        template: RecurringTemplate,
        startDate: LocalDate,
        endDate: LocalDate?,
        targetMonth: YearMonth,
        monthStep: Int
    ): List<ScheduledOccurrenceSpec> {
        val startYm = YearMonth.from(startDate)
        val monthsDiff = ChronoUnit.MONTHS.between(startYm, targetMonth)
        if (monthsDiff < 0 || monthsDiff % monthStep != 0L) return emptyList()

        val dueDate = FinanceRules.computeDueDateForMonth(
            year = targetMonth.year,
            month = targetMonth.monthValue,
            dueDay = template.dueDayOfMonth
        )
        if (dueDate.isBefore(startDate)) return emptyList()
        if (endDate != null && dueDate.isAfter(endDate)) return emptyList()

        val periodKey = String.format("%04d-%02d", targetMonth.year, targetMonth.monthValue)
        return listOf(
            ScheduledOccurrenceSpec(
                periodKey = periodKey,
                dueDateEpochDay = dueDate.toEpochDay()
            )
        )
    }

    private fun computeDayInterval(
        startDate: LocalDate,
        endDate: LocalDate?,
        monthStart: LocalDate,
        monthEnd: LocalDate,
        stepDays: Long
    ): List<ScheduledOccurrenceSpec> {
        val firstDate = if (!monthStart.isAfter(startDate)) {
            startDate
        } else {
            val daysBetween = ChronoUnit.DAYS.between(startDate, monthStart)
            val steps = (daysBetween + stepDays - 1L) / stepDays
            startDate.plusDays(steps * stepDays)
        }

        val results = mutableListOf<ScheduledOccurrenceSpec>()
        var cursor = firstDate
        while (!cursor.isAfter(monthEnd)) {
            if (endDate != null && cursor.isAfter(endDate)) break
            results += ScheduledOccurrenceSpec(
                periodKey = cursor.toString(),
                dueDateEpochDay = cursor.toEpochDay()
            )
            cursor = cursor.plusDays(stepDays)
        }
        return results
    }
}
