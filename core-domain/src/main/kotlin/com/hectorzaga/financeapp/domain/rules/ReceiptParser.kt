// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.domain.rules

import com.hectorzaga.financeapp.domain.model.Category
import com.hectorzaga.financeapp.domain.model.CurrencyCode
import com.hectorzaga.financeapp.domain.model.TransactionType
import java.time.LocalDate
import java.util.Locale

data class ReceiptLineItem(
    val name: String,
    val quantity: Int? = null,
    val amountCents: Long
)

data class ParsedReceipt(
    val merchantName: String?,
    val documentTypeLabel: String?,
    val totalAmountCents: Long?,
    val items: List<ReceiptLineItem>,
    val formattedDescription: String,
    val isBilled: Boolean,
    val detectedEpochDay: Long?,
    val suggestedCategoryId: String?,
    val rawText: String
)

/**
 * Pequeña IA heurística on-device para interpretar boletas y facturas escaneadas con OCR:
 * - Detecta tipo de comprobante (Factura / Boleta / Ticket) y marca `isBilled`.
 * - Extrae el monto total (priorizando palabras clave de cierre y descartando subtotales/IGV/vuelto).
 * - Extrae el detalle de cada producto/ítem con su monto y cantidad.
 * - Detecta fecha de emisión y sugiere la categoría de gasto más probable.
 */
object ReceiptParser {

    // Coincide montos como 45.90, 1,250.50, 45,90, S/ 45.90, S/.45.90
    private val moneyRegex = Regex(
        """(?i)(?:S/\.?|PEN|USD|\$)?\s*(\d{1,3}(?:[.,]\d{3})*[.,]\d{2}|\d+[.,]\d{2})(?!\d)"""
    )

    private val totalKeywords = listOf(
        "IMPORTE TOTAL",
        "TOTAL A PAGAR",
        "TOTAL PAGAR",
        "MONTO TOTAL",
        "TOTAL GENERAL",
        "TOTAL NETO",
        "TOTAL VENTA",
        "TOTAL S/",
        "TOTAL USD",
        "TOTAL:"
    )

    private val nonTotalKeywords = listOf(
        "SUBTOTAL",
        "SUB TOTAL",
        "SUB-TOTAL",
        "OP. GRAV",
        "OP GRAV",
        "OP.GRAV",
        "GRAVADA",
        "INAFECTA",
        "EXONERADA",
        "I.G.V",
        "IGV",
        "I.C.B.P",
        "ICBPER",
        "DESCUENTO",
        "DSCTO",
        "DCTO",
        "VUELTO",
        "CAMBIO",
        "EFECTIVO",
        "RECIBIDO",
        "TARJETA",
        "VISA",
        "MASTERCARD",
        "YAPE",
        "PLIN",
        "REDONDEO"
    )

    private val nonItemLineKeywords = nonTotalKeywords + listOf(
        "TOTAL",
        "R.U.C",
        "RUC",
        "BOLETA",
        "FACTURA",
        "COMPROBANTE",
        "TICKET",
        "SUNAT",
        "FECHA",
        "HORA",
        "EMISION",
        "CAJA",
        "CAJERO",
        "VENDEDOR",
        "CLIENTE",
        "SENOR",
        "SEÑOR",
        "DNI",
        "DIRECCION",
        "DIRECCIÓN",
        "TELEFONO",
        "TELÉFONO",
        "TELF",
        "CEL:",
        "CANT",
        "DESCRIPCION",
        "DESCRIPCIÓN",
        "PRECIO",
        "P.UNIT",
        "P. UNIT",
        "IMPORTE",
        "SON:",
        "GRACIAS",
        "REPRESENTACION",
        "REPRESENTACIÓN",
        "AUTORIZADO",
        "RESOLUCION",
        "RESOLUCIÓN",
        "CONSULTA",
        "WWW.",
        "HTTP",
        "@",
        "AV.",
        "JR.",
        "CALLE",
        "URB.",
        "MZ.",
        "LOTE",
        "LIMA",
        "CALLAO",
        "PERU",
        "PERÚ",
        "MONEDA",
        "SOLES"
    )

    private val dateSlashRegex = Regex("""\b(\d{1,2})[/\-](\d{1,2})[/\-](\d{2,4})\b""")
    private val dateIsoRegex = Regex("""\b(20\d{2})[/\-](\d{1,2})[/\-](\d{1,2})\b""")

    private val categoryKeywords: Map<String, List<String>> = mapOf(
        "aliment" to listOf(
            "RESTAURANTE", "POLLERIA", "POLLERÍA", "CHIFA", "PIZZA", "BURGER", "CAFE", "CAFÉ",
            "PANADERIA", "PANADERÍA", "BODEGA", "MINIMARKET", "MARKET", "SUPERMERCADO", "PLAZA VEA",
            "TOTTUS", "METRO", "WONG", "VIVANDA", "MASS", "TAMBO", "OXXO", "MCDONALD", "KFC",
            "POPEYES", "BEMBOS", "STARBUCKS", "MENU", "MENÚ", "ALMUERZO", "DESAYUNO", "CENA",
            "LECHE", "PAN", "ARROZ", "POLLO", "CARNE", "AGUA", "GASEOSA", "COCA COLA", "INCA KOLA",
            "CERVEZA", "FRUTA", "VERDURA", "HUEVO", "QUESO", "GALLETA", "HELADO", "MAKI", "SUSHI"
        ),
        "salud" to listOf(
            "FARMACIA", "BOTICA", "INKAFARMA", "MIFARMA", "CLINICA", "CLÍNICA", "HOSPITAL",
            "LABORATORIO", "CONSULTA MEDICA", "DENTAL", "ODONTOLOG", "OPTICA", "ÓPTICA",
            "PARACETAMOL", "IBUPROFENO", "AMOXICILINA", "JARABE", "PASTILLA", "VITAMINA", "RECETA"
        ),
        "transport" to listOf(
            "GRIFO", "PRIMAX", "REPSOL", "PETROPERU", "PECSA", "GASOLINA", "GASOHOL", "GLP", "GNV",
            "PEAJE", "ESTACIONAMIENTO", "COCHERA", "TAXI", "UBER", "DIDI", "CABIFY", "PASAJE",
            "METROPOLITANO", "CORREDOR", "TREN", "LLANTA", "TALLER", "LAVADO"
        ),
        "servicio" to listOf(
            "LUZ DEL SUR", "ENEL", "PLUZ", "SEDAPAL", "CALIDDA", "CÁLIDDA", "MOVISTAR", "CLARO",
            "ENTEL", "BITEL", "WIN", "INTERNET", "TELEFONIA", "TELEFONÍA", "ENERGIA", "AGUA POTABLE",
            "RECIBO", "LAVANDERIA", "LAVANDERÍA", "FERRETERIA", "FERRETERÍA", "SODIMAC", "PROMART", "MAESTRO"
        ),
        "entreten" to listOf(
            "CINEPLANET", "CINEMARK", "CINEPOLIS", "CINÉPOLIS", "CINE", "ENTRADA", "TEATRO",
            "CONCIERTO", "BAR", "DISCOTECA", "BOLICHE", "STEAM", "PLAYSTATION", "NINTENDO", "XBOX"
        ),
        "educaci" to listOf(
            "LIBRERIA", "LIBRERÍA", "TAI LOY", "UTIL", "ÚTILES", "CUADERNO", "LIBRO", "COLEGIO",
            "UNIVERSIDAD", "INSTITUTO", "CURSO", "PENSION", "PENSIÓN", "MATRICULA", "MATRÍCULA", "FOTOCOPIA"
        ),
        "vivienda" to listOf(
            "ALQUILER", "CONDOMINIO", "MANTENIMIENTO", "INMOBILIARIA", "MUEBLE", "COLCHON", "HOGAR"
        ),
        "suscrip" to listOf(
            "NETFLIX", "SPOTIFY", "DISNEY", "PRIME VIDEO", "HBO", "MAX", "YOUTUBE", "ICLOUD",
            "GOOGLE ONE", "CHATGPT", "OPENAI", "GITHUB", "PLAN MENSUAL", "SUSCRIPCION"
        )
    )

    fun parse(
        lines: List<String>,
        categories: List<Category> = emptyList(),
        currency: CurrencyCode = CurrencyCode.PEN
    ): ParsedReceipt {
        val cleanedLines = lines
            .map { it.replace(Regex("\\s+"), " ").trim() }
            .filter { it.isNotEmpty() }

        val rawText = cleanedLines.joinToString("\n")
        val upperFull = rawText.uppercase(Locale.ROOT)

        val documentType = detectDocumentType(upperFull)
        val isBilled = documentType == "Factura" ||
            documentType == "Boleta" ||
            "RUC" in upperFull ||
            "R.U.C" in upperFull ||
            "IGV" in upperFull ||
            "I.G.V" in upperFull ||
            "SUNAT" in upperFull

        val merchantName = detectMerchantName(cleanedLines)
        val detectedEpochDay = detectDateEpochDay(cleanedLines)
        val explicitTotal = detectExplicitTotal(cleanedLines)
        val items = extractLineItems(cleanedLines, explicitTotal)

        val totalAmountCents = explicitTotal
            ?: items.takeIf { it.isNotEmpty() }?.sumOf { it.amountCents }
            ?: detectFallbackTotal(cleanedLines)

        val formattedDescription = buildFormattedDescription(
            items = items,
            merchantName = merchantName,
            documentType = documentType,
            currency = currency
        )

        val suggestedCategoryId = suggestCategoryId(upperFull, categories)

        return ParsedReceipt(
            merchantName = merchantName,
            documentTypeLabel = documentType,
            totalAmountCents = totalAmountCents,
            items = items,
            formattedDescription = formattedDescription,
            isBilled = isBilled,
            detectedEpochDay = detectedEpochDay,
            suggestedCategoryId = suggestedCategoryId,
            rawText = rawText
        )
    }

    private fun detectDocumentType(upperFull: String): String? = when {
        "FACTURA" in upperFull -> "Factura"
        "BOLETA" in upperFull -> "Boleta"
        "TICKET" in upperFull || "NOTA DE VENTA" in upperFull -> "Ticket"
        else -> null
    }

    private fun detectMerchantName(lines: List<String>): String? {
        val ignoredPrefixes = listOf(
            "RUC", "R.U.C", "BOLETA", "FACTURA", "TICKET", "FECHA", "HORA",
            "AV.", "JR.", "CALLE", "URB.", "TEL", "CEL", "WWW", "HTTP", "SUNAT", "LIMA", "CALLAO"
        )
        return lines.take(6).firstOrNull { line ->
            val u = line.uppercase(Locale.ROOT)
            val hasLetters = line.any { it.isLetter() }
            val notPureNumber = line.count { it.isLetter() } >= 3
            val notIgnored = ignoredPrefixes.none { u.startsWith(it) || u == it }
            val noMoney = moneyRegex.find(line) == null
            hasLetters && notPureNumber && notIgnored && noMoney && line.length in 3..55
        }?.let { cleanDisplayText(it) }
    }

    private fun detectDateEpochDay(lines: List<String>): Long? {
        for (line in lines) {
            dateIsoRegex.find(line)?.let { m ->
                val year = m.groupValues[1].toIntOrNull()
                val month = m.groupValues[2].toIntOrNull()
                val day = m.groupValues[3].toIntOrNull()
                if (year != null && month != null && day != null) {
                    runCatching { LocalDate.of(year, month, day) }.getOrNull()?.let {
                        return it.toEpochDay()
                    }
                }
            }
            dateSlashRegex.find(line)?.let { m ->
                val day = m.groupValues[1].toIntOrNull()
                val month = m.groupValues[2].toIntOrNull()
                val rawYear = m.groupValues[3].toIntOrNull()
                val year = when {
                    rawYear == null -> null
                    rawYear < 100 -> 2000 + rawYear
                    else -> rawYear
                }
                if (year != null && month != null && day != null && year in 2018..2035) {
                    runCatching { LocalDate.of(year, month, day) }.getOrNull()?.let {
                        return it.toEpochDay()
                    }
                }
            }
        }
        return null
    }

    private fun detectExplicitTotal(lines: List<String>): Long? {
        // 1. Buscar desde abajo hacia arriba las palabras clave fuertes de TOTAL
        for (i in lines.indices.reversed()) {
            val line = lines[i]
            val u = line.uppercase(Locale.ROOT)
            if (nonTotalKeywords.any { it in u }) continue

            val isStrongTotal = totalKeywords.any { it in u }
            val isGenericTotal = !isStrongTotal && Regex("""\bTOTAL\b""").containsMatchIn(u)
            if (!isStrongTotal && !isGenericTotal) continue

            val amounts = extractMoneyCents(line)
            if (amounts.isNotEmpty()) {
                return amounts.last()
            }
            // A veces el monto viene en la línea inmediatamente siguiente
            if (i + 1 < lines.size) {
                val nextAmounts = extractMoneyCents(lines[i + 1])
                if (nextAmounts.isNotEmpty()) {
                    return nextAmounts.last()
                }
            }
        }
        return null
    }

    private fun detectFallbackTotal(lines: List<String>): Long? {
        if (lines.isEmpty()) return null
        val startIndex = (lines.size / 3).coerceAtLeast(0)
        val candidates = mutableListOf<Long>()
        for (i in startIndex until lines.size) {
            val u = lines[i].uppercase(Locale.ROOT)
            if (nonTotalKeywords.any { it in u }) continue
            candidates += extractMoneyCents(lines[i])
        }
        return candidates.filter { it in 10L..100_000_000L }.maxOrNull()
    }

    private fun extractLineItems(lines: List<String>, knownTotalCents: Long?): List<ReceiptLineItem> {
        val items = mutableListOf<ReceiptLineItem>()
        for (line in lines) {
            val u = line.uppercase(Locale.ROOT)
            if (nonItemLineKeywords.any { it in u }) continue

            val matches = moneyRegex.findAll(line).toList()
            if (matches.isEmpty()) continue

            val lastMatch = matches.last()
            val amountCents = parseMoneyStringToCents(lastMatch.groupValues[1]) ?: continue
            if (amountCents <= 0L) continue
            if (knownTotalCents != null && knownTotalCents > 0L && amountCents > knownTotalCents) continue

            // El nombre del ítem es el texto antes del primer monto monetario de la línea
            val firstMoneyStart = matches.first().range.first
            var rawName = line.substring(0, firstMoneyStart).trim()

            // Extraer cantidad opcional al inicio (ej: "2x Leche", "2 X Leche", "2 UN Leche", "3 Leche")
            var quantity: Int? = null
            val qtyPrefix = Regex("""^(\d{1,3})\s*(?:[xX]|UN|UND|U\.|PZ|PZA)?\s+(.+)$""").find(rawName)
            if (qtyPrefix != null) {
                val parsedQty = qtyPrefix.groupValues[1].toIntOrNull()
                val rest = qtyPrefix.groupValues[2].trim()
                if (parsedQty != null && parsedQty in 1..999 && rest.count { it.isLetter() } >= 2) {
                    quantity = parsedQty
                    rawName = rest
                }
            }

            // Limpiar códigos numéricos largos al inicio (ej. código de barras / SKU)
            rawName = rawName
                .replace(Regex("""^\d{5,}\s+"""), "")
                .replace(Regex("""[\-\.\:\|]+$"""), "")
                .trim()

            if (rawName.length < 2 || rawName.count { it.isLetter() } < 2) continue

            val cleanedName = cleanDisplayText(rawName)
            items += ReceiptLineItem(
                name = cleanedName,
                quantity = quantity,
                amountCents = amountCents
            )
        }
        return items
    }

    private fun buildFormattedDescription(
        items: List<ReceiptLineItem>,
        merchantName: String?,
        documentType: String?,
        currency: CurrencyCode
    ): String {
        if (items.isNotEmpty()) {
            return items.joinToString("\n") { item ->
                val qtyPart = item.quantity?.takeIf { it > 1 }?.let { "${it}x " } ?: ""
                val pricePart = formatCompactCents(item.amountCents, currency)
                "$qtyPart${item.name} ($pricePart)"
            }
        }
        return when {
            !merchantName.isNullOrBlank() && !documentType.isNullOrBlank() -> "$documentType - $merchantName"
            !merchantName.isNullOrBlank() -> merchantName
            !documentType.isNullOrBlank() -> "Compra ($documentType)"
            else -> ""
        }
    }

    private fun suggestCategoryId(upperFull: String, categories: List<Category>): String? {
        val expenseCategories = categories.filter { it.type == TransactionType.EXPENSE && it.isActive }
        if (expenseCategories.isEmpty()) return null

        var bestCategoryKey: String? = null
        var bestScore = 0
        for ((catPrefix, keywords) in categoryKeywords) {
            val score = keywords.count { it in upperFull }
            if (score > bestScore) {
                bestScore = score
                bestCategoryKey = catPrefix
            }
        }
        if (bestCategoryKey == null) return null

        return expenseCategories.firstOrNull { cat ->
            val normName = cat.name.lowercase(Locale.ROOT)
                .replace("á", "a")
                .replace("é", "e")
                .replace("í", "i")
                .replace("ó", "o")
                .replace("ú", "u")
            bestCategoryKey in normName
        }?.id
    }

    private fun extractMoneyCents(line: String): List<Long> =
        moneyRegex.findAll(line)
            .mapNotNull { parseMoneyStringToCents(it.groupValues[1]) }
            .toList()

    internal fun parseMoneyStringToCents(raw: String): Long? {
        val cleaned = raw.trim().replace(" ", "")
        if (cleaned.isEmpty()) return null

        val normalized = when {
            ',' in cleaned && '.' in cleaned -> {
                // El último separador es el decimal
                if (cleaned.lastIndexOf(',') > cleaned.lastIndexOf('.')) {
                    cleaned.replace(".", "").replace(',', '.')
                } else {
                    cleaned.replace(",", "")
                }
            }
            ',' in cleaned -> {
                val parts = cleaned.split(',')
                if (parts.size == 2 && parts[1].length == 2) {
                    cleaned.replace(',', '.')
                } else {
                    cleaned.replace(",", "")
                }
            }
            else -> cleaned
        }
        return FinanceRules.parseAmountToCents(normalized)
    }

    private fun formatCompactCents(cents: Long, currency: CurrencyCode): String {
        val whole = cents / 100L
        val dec = cents % 100L
        return "${currency.symbol} $whole.${String.format(Locale.US, "%02d", dec)}"
    }

    private fun cleanDisplayText(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return trimmed
        // Si todo está en MAYÚSCULAS, convertir a formato oración legible
        val letters = trimmed.filter { it.isLetter() }
        val isAllCaps = letters.isNotEmpty() && letters.all { it.isUpperCase() }
        return if (isAllCaps) {
            trimmed.lowercase(Locale("es", "PE"))
                .replaceFirstChar { it.titlecase(Locale("es", "PE")) }
        } else {
            trimmed
        }
    }
}
