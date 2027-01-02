// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.domain.rules

import com.hectorzaga.financeapp.domain.model.RecurringFrequency
import com.hectorzaga.financeapp.domain.model.RecurringTemplate
import com.hectorzaga.financeapp.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class RecurringSchedulerTest {

    private fun baseTemplate(
        frequency: RecurringFrequency,
        startDate: LocalDate,
        endDate: LocalDate? = null,
        dueDay: Int = startDate.dayOfMonth,
        customIntervalDays: Int? = null,
        isActive: Boolean = true
    ) = RecurringTemplate(
        id = "tpl-1",
        workspaceId = "ws-1",
        type = TransactionType.EXPENSE,
        name = "Internet",
        expectedAmountCents = 10000L,
        categoryId = "cat-1",
        frequency = frequency,
        customIntervalDays = customIntervalDays,
        startDateEpochDay = startDate.toEpochDay(),
        endDateEpochDay = endDate?.toEpochDay(),
        dueDayOfMonth = dueDay,
        isActive = isActive,
        createdBy = "admin-1",
        createdAtMillis = 1L,
        updatedAtMillis = 1L
    )

    @Test
    fun `monthly template clamps due day 31 in february and respects start and end dates`() {
        val tpl = baseTemplate(
            frequency = RecurringFrequency.MONTHLY,
            startDate = LocalDate.of(2026, 1, 1),
            endDate = LocalDate.of(2026, 3, 15),
            dueDay = 31
        )
        val feb = RecurringScheduler.computeOccurrencesForMonth(tpl, YearMonth.of(2026, 2))
        assertEquals(1, feb.size)
        assertEquals("2026-02", feb[0].periodKey)
        assertEquals(LocalDate.of(2026, 2, 28).toEpochDay(), feb[0].dueDateEpochDay)

        // March due date would be March 31 which is after endDate (March 15)
        val mar = RecurringScheduler.computeOccurrencesForMonth(tpl, YearMonth.of(2026, 3))
        assertTrue(mar.isEmpty())
    }

    @Test
    fun `quarterly template triggers only every 3 months`() {
        val tpl = baseTemplate(
            frequency = RecurringFrequency.QUARTERLY,
            startDate = LocalDate.of(2026, 1, 10),
            dueDay = 10
        )
        assertEquals(1, RecurringScheduler.computeOccurrencesForMonth(tpl, YearMonth.of(2026, 1)).size)
        assertEquals(0, RecurringScheduler.computeOccurrencesForMonth(tpl, YearMonth.of(2026, 2)).size)
        assertEquals(0, RecurringScheduler.computeOccurrencesForMonth(tpl, YearMonth.of(2026, 3)).size)
        assertEquals(1, RecurringScheduler.computeOccurrencesForMonth(tpl, YearMonth.of(2026, 4)).size)
    }

    @Test
    fun `weekly template generates multiple occurrences in one month`() {
        val tpl = baseTemplate(
            frequency = RecurringFrequency.WEEKLY,
            startDate = LocalDate.of(2026, 12, 1)
        )
        val dec = RecurringScheduler.computeOccurrencesForMonth(tpl, YearMonth.of(2026, 12))
        assertEquals(5, dec.size)
        assertEquals("2026-12-01", dec[0].periodKey)
        assertEquals("2026-12-29", dec[4].periodKey)
    }

    @Test
    fun `biweekly template with two days generates both dates clamped to month length`() {
        val tpl = baseTemplate(
            frequency = RecurringFrequency.BIWEEKLY,
            startDate = LocalDate.of(2026, 1, 1),
            dueDay = 15
        ).copy(secondDueDayOfMonth = 30)

        val feb = RecurringScheduler.computeOccurrencesForMonth(tpl, YearMonth.of(2026, 2))
        assertEquals(2, feb.size)
        assertEquals("2026-02-15", feb[0].periodKey)
        assertEquals("2026-02-28", feb[1].periodKey)
    }

    @Test
    fun `inactive template generates no occurrences`() {
        val tpl = baseTemplate(
            frequency = RecurringFrequency.MONTHLY,
            startDate = LocalDate.of(2026, 1, 1),
            isActive = false
        )
        assertTrue(RecurringScheduler.computeOccurrencesForMonth(tpl, YearMonth.of(2026, 12)).isEmpty())
    }
}
