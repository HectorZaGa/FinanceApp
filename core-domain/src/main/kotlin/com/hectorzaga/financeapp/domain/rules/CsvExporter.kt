// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.domain.rules

import com.hectorzaga.financeapp.domain.model.Category
import com.hectorzaga.financeapp.domain.model.CurrencyCode
import com.hectorzaga.financeapp.domain.model.PaymentMethod
import com.hectorzaga.financeapp.domain.model.Transaction
import com.hectorzaga.financeapp.domain.model.TransactionType
import java.time.LocalDate
import java.util.Locale

object CsvExporter {

    fun exportTransactionsCsv(
        transactions: List<Transaction>,
        currency: CurrencyCode,
        categoriesById: Map<String, Category>,
        methodsById: Map<String, PaymentMethod>
    ): String {
        val sb = StringBuilder()
        // UTF-8 BOM para que Excel abra acentos y símbolos sin corrupción
        sb.append('\uFEFF')
        sb.appendLine("Fecha,Tipo,Descripción,Categoría,Método de pago,Moneda,Importe,Usuario,Estado,Observaciones")

        val sorted = transactions.sortedWith(
            compareByDescending<Transaction> { it.occurredOnEpochDay }
                .thenByDescending { it.createdAtMillis }
        )

        for (tx in sorted) {
            val date = LocalDate.ofEpochDay(tx.occurredOnEpochDay).toString()
            val typeLabel = if (tx.type == TransactionType.INCOME) "Ingreso" else "Gasto"
            val catName = categoriesById[tx.categoryId]?.name ?: ""
            val pmName = methodsById[tx.paymentMethodId]?.name ?: ""
            val amountStr = String.format(Locale.US, "%.2f", tx.amountCents / 100.0)
            val fields = listOf(
                date,
                typeLabel,
                tx.description,
                catName,
                pmName,
                currency.name,
                amountStr,
                tx.createdByName,
                tx.approvalStatus.name,
                tx.notes
            )
            sb.appendLine(fields.joinToString(",") { escapeCsv(it) })
        }
        return sb.toString()
    }

    internal fun escapeCsv(raw: String): String {
        val needsQuotes = raw.contains(',') || raw.contains('"') || raw.contains('\n') || raw.contains('\r')
        if (!needsQuotes) return raw
        return "\"" + raw.replace("\"", "\"\"") + "\""
    }
}
