// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.domain.rules

import com.hectorzaga.financeapp.domain.model.Category
import com.hectorzaga.financeapp.domain.model.CurrencyCode
import com.hectorzaga.financeapp.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ReceiptParserTest {

    @Test
    fun `parses Peruvian boleta with total, items, date, billed flag and category`() {
        val lines = listOf(
            "SUPERMERCADOS PERUANOS S.A.",
            "PLAZA VEA SAN MIGUEL",
            "RUC: 20100070970",
            "BOLETA DE VENTA ELECTRONICA",
            "FECHA: 28/12/2026",
            "CANT  DESCRIPCION          IMPORTE",
            "2x LECHE GLORIA AZUL 400G  9.00",
            "1 PAN FRANCES X 6          3.50",
            "ARROZ COSTEÑO 1KG          5.40",
            "OP. GRAVADA                15.17",
            "I.G.V. 18%                 2.73",
            "IMPORTE TOTAL S/           17.90",
            "EFECTIVO                   20.00",
            "VUELTO                     2.10",
            "GRACIAS POR SU COMPRA"
        )
        val categories = listOf(
            Category("cat-food", "ws", "Alimentación", "", "restaurant", "#F59E0B", TransactionType.EXPENSE, true),
            Category("cat-health", "ws", "Salud", "", "medical_services", "#EF4444", TransactionType.EXPENSE, true)
        )

        val parsed = ReceiptParser.parse(lines, categories, CurrencyCode.PEN)

        assertEquals(1790L, parsed.totalAmountCents)
        assertEquals(3, parsed.items.size)
        assertEquals(2, parsed.items[0].quantity)
        assertEquals(900L, parsed.items[0].amountCents)
        assertEquals(350L, parsed.items[1].amountCents)
        assertEquals(540L, parsed.items[2].amountCents)
        assertTrue(parsed.formattedDescription.contains("2x Leche gloria azul 400g (S/ 9.00)"))
        assertTrue(parsed.formattedDescription.contains("Pan frances x 6 (S/ 3.50)"))
        assertTrue(parsed.formattedDescription.contains("Arroz costeño 1kg (S/ 5.40)"))
        assertTrue(parsed.isBilled)
        assertEquals("Boleta", parsed.documentTypeLabel)
        assertEquals(LocalDate.of(2026, 12, 28).toEpochDay(), parsed.detectedEpochDay)
        assertEquals("cat-food", parsed.suggestedCategoryId)
    }

    @Test
    fun `handles total on next line and comma decimal format`() {
        val lines = listOf(
            "BOTICA INKAFARMA",
            "FACTURA ELECTRONICA",
            "PARACETAMOL 500MG   12,50",
            "VITAMINA C          18,00",
            "TOTAL A PAGAR",
            "S/ 30,50"
        )
        val categories = listOf(
            Category("cat-health", "ws", "Salud", "", "medical_services", "#EF4444", TransactionType.EXPENSE, true)
        )

        val parsed = ReceiptParser.parse(lines, categories, CurrencyCode.PEN)

        assertEquals(3050L, parsed.totalAmountCents)
        assertEquals(2, parsed.items.size)
        assertEquals("Factura", parsed.documentTypeLabel)
        assertTrue(parsed.isBilled)
        assertEquals("cat-health", parsed.suggestedCategoryId)
    }
}
