// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.ui

import com.hectorzaga.financeapp.domain.model.RecurringFrequency
import com.hectorzaga.financeapp.domain.model.TransactionType

data class TransactionFormDraft(
    val type: TransactionType = TransactionType.EXPENSE,
    val description: String = "",
    val amountText: String = "",
    val occurredOnEpochDay: Long? = null,
    val categoryId: String = "",
    val paymentMethodId: String = "",
    val isBilled: Boolean = false,
    val notes: String = ""
) {
    fun hasContent(): Boolean =
        description.isNotBlank() ||
            amountText.isNotBlank() ||
            notes.isNotBlank()
}

data class RecurringTemplateFormDraft(
    val type: TransactionType = TransactionType.EXPENSE,
    val name: String = "",
    val description: String = "",
    val amountText: String = "",
    val lateFeeText: String = "",
    val frequency: RecurringFrequency = RecurringFrequency.MONTHLY,
    val customIntervalText: String = "30",
    val dueDayOfMonth: Int? = null,
    val secondDueDayOfMonth: Int? = null,
    val startDateEpochDay: Long? = null,
    val endDateEpochDay: Long? = null,
    val responsibleUserId: String? = null,
    val categoryId: String = "",
    val notes: String = ""
) {
    fun hasContent(): Boolean =
        name.isNotBlank() ||
            amountText.isNotBlank() ||
            description.isNotBlank() ||
            notes.isNotBlank() ||
            lateFeeText.isNotBlank()
}
