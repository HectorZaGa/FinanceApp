// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.hectorzaga.financeapp.domain.model.Category
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

data class QrReceiptParseResult(
    val rawValue: String,
    val amountText: String?,
    val suggestedDescription: String?,
    val suggestedCategoryId: String?,
    val notesSummary: String,
    val fieldCount: Int
)

object ReceiptQrHelper {

    suspend fun scanQrFromUri(
        context: Context,
        uri: Uri,
        categories: List<Category>
    ): Result<QrReceiptParseResult> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = decodeScaledBitmap(context, uri)
                ?: error("No se pudo cargar la imagen seleccionada.")
            val rawValue = try {
                decodeQrFromBitmap(bitmap)?.trim()
            } finally {
                bitmap.recycle()
            }

            if (rawValue.isNullOrBlank()) {
                error("No se detectó ningún código QR en la imagen.")
            }

            parseQrPayload(rawValue, categories)
        }
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxDimension: Int = 1600): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val origWidth = boundsOpts.outWidth
        val origHeight = boundsOpts.outHeight
        if (origWidth <= 0 || origHeight <= 0) return null

        var sampleSize = 1
        while (origWidth / sampleSize > maxDimension || origHeight / sampleSize > maxDimension) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        }
    }

    private fun decodeQrFromBitmap(bitmap: Bitmap): String? {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        val baseSource = RGBLuminanceSource(width, height, pixels)
        val sources: List<LuminanceSource> = listOf(baseSource, baseSource.invert())
        val hints = mapOf(
            DecodeHintType.TRY_HARDER to true,
            DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
            DecodeHintType.CHARACTER_SET to "UTF-8"
        )
        val reader = MultiFormatReader().apply { setHints(hints) }

        for (source in sources) {
            val attempts = listOf(
                BinaryBitmap(HybridBinarizer(source)),
                BinaryBitmap(GlobalHistogramBinarizer(source))
            )
            for (binaryBitmap in attempts) {
                try {
                    val result = reader.decodeWithState(binaryBitmap)
                    if (!result.text.isNullOrBlank()) return result.text
                } catch (_: NotFoundException) {
                    // Intentar siguiente binarizador o luminancia invertida
                } finally {
                    reader.reset()
                }
            }
        }
        return null
    }

    fun parseQrPayload(
        rawValue: String,
        categories: List<Category>
    ): QrReceiptParseResult {
        val trimmed = rawValue.trim()
        val lines = trimmed.lines().map { it.trim() }.filter { it.isNotEmpty() }

        // 1. Formato CPE / SUNAT Perú con pipes: RUC|TIPO|SERIE|CORRELATIVO|IGV|TOTAL|FECHA|DOC_TIPO|DOC_NUM|HASH
        val pipeParts = trimmed.split("|").map { it.trim() }
        if (pipeParts.size >= 6 && pipeParts[0].matches(Regex("\\d{11}"))) {
            val ruc = pipeParts[0]
            val docType = when (pipeParts.getOrNull(1)) {
                "01" -> "Factura"
                "03" -> "Boleta"
                "07" -> "Nota de crédito"
                "08" -> "Nota de débito"
                else -> "Comprobante"
            }
            val serie = pipeParts.getOrNull(2).orEmpty()
            val correlativo = pipeParts.getOrNull(3).orEmpty()
            val igv = parseAmountString(pipeParts.getOrNull(4))
            val total = parseAmountString(pipeParts.getOrNull(5))
            val dateStr = pipeParts.getOrNull(6).orEmpty()
            val docLabel = listOf(serie, correlativo).filter { it.isNotEmpty() }.joinToString("-")

            val desc = listOf(docType, docLabel.ifBlank { "RUC $ruc" }).joinToString(" ").trim()
            val detailLines = buildList {
                add("QR CPE: $docType $docLabel (RUC $ruc)")
                if (dateStr.isNotBlank()) add("Fecha: $dateStr")
                if (igv != null) add("IGV: $igv")
                if (total != null) add("Total: $total")
            }
            val categoryId = matchCategory(desc, categories)
            val fields = (if (total != null) 1 else 0) + 1
            return QrReceiptParseResult(
                rawValue = trimmed,
                amountText = total,
                suggestedDescription = desc,
                suggestedCategoryId = categoryId,
                notesSummary = detailLines.joinToString("\n"),
                fieldCount = fields
            )
        }

        // 2. JSON estructurado (ej. {"merchant":"...","total":45.5,"items":[...]})
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
            val merchant = extractJsonString(trimmed, listOf("merchant", "comercio", "vendor", "establecimiento", "title", "description", "razonSocial"))
            val total = extractJsonNumber(trimmed, listOf("total", "amount", "importe", "monto"))
            val items = extractJsonItems(trimmed)
            val desc = merchant ?: items.firstOrNull()
            val detailLines = buildList {
                if (merchant != null) add("Comercio: $merchant")
                if (total != null) add("Total QR: $total")
                if (items.isNotEmpty()) {
                    add("Detalle:")
                    items.take(8).forEach { add("• $it") }
                }
            }
            val categoryId = matchCategory(listOfNotNull(merchant, items.joinToString(" ")).joinToString(" "), categories)
            val fields = (if (total != null) 1 else 0) + (if (desc != null) 1 else 0) + (if (items.isNotEmpty()) 1 else 0)
            return QrReceiptParseResult(
                rawValue = trimmed,
                amountText = total,
                suggestedDescription = desc,
                suggestedCategoryId = categoryId,
                notesSummary = if (detailLines.isEmpty()) "QR: $trimmed" else detailLines.joinToString("\n"),
                fieldCount = fields.coerceAtLeast(1)
            )
        }

        // 3. Texto multi-línea / URL con parámetros / QR de boleta o Yape/Plin/factura
        val total = extractTotalFromText(trimmed)
        val merchant = extractMerchant(lines, trimmed)
        val detailLines = lines.filter { line ->
            val lower = line.lowercase(Locale.ROOT)
            !lower.startsWith("http") && line.length in 2..120
        }.take(10)

        val notes = if (detailLines.size > 1) {
            detailLines.joinToString("\n")
        } else {
            "QR: $trimmed"
        }
        val categoryId = matchCategory(trimmed, categories)
        val fields = (if (total != null) 1 else 0) + (if (merchant != null) 1 else 0)

        return QrReceiptParseResult(
            rawValue = trimmed,
            amountText = total,
            suggestedDescription = merchant,
            suggestedCategoryId = categoryId,
            notesSummary = notes,
            fieldCount = fields.coerceAtLeast(1)
        )
    }

    private fun parseAmountString(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.replace(Regex("[^0-9.,]"), "").replace(",", ".")
        val value = cleaned.toDoubleOrNull() ?: return null
        if (value <= 0.0 || value > 10_000_000.0) return null
        return String.format(Locale.US, "%.2f", value)
    }

    private fun extractTotalFromText(text: String): String? {
        val patterns = listOf(
            Regex("(?:total|importe|monto|amount|pagar|s/|pen|usd)\\s*[:=]?\\s*([0-9]+[.,][0-9]{2})", RegexOption.IGNORE_CASE),
            Regex("(?:total|amount|amt)=([0-9]+(?:\\.[0-9]{1,2})?)", RegexOption.IGNORE_CASE)
        )
        for (regex in patterns) {
            val match = regex.find(text) ?: continue
            val parsed = parseAmountString(match.groupValues.getOrNull(1))
            if (parsed != null) return parsed
        }
        return null
    }

    private fun extractMerchant(lines: List<String>, raw: String): String? {
        val firstLine = lines.firstOrNull { line ->
            val l = line.lowercase(Locale.ROOT)
            !l.startsWith("http") && !l.matches(Regex("[0-9|.,:/\\-]+")) && line.length >= 2
        }
        if (firstLine != null) return firstLine.take(60)

        val uriMatch = Regex("(?:merchant|comercio|store|name)=([^&\\s]+)", RegexOption.IGNORE_CASE).find(raw)
        if (uriMatch != null) {
            return Uri.decode(uriMatch.groupValues[1]).replace('+', ' ').take(60)
        }
        return null
    }

    private fun extractJsonString(json: String, keys: List<String>): String? {
        for (key in keys) {
            val regex = Regex("\"$key\"\\s*:\\s*\"([^\"]+)\"", RegexOption.IGNORE_CASE)
            val m = regex.find(json)
            if (m != null) return m.groupValues[1].trim().take(60)
        }
        return null
    }

    private fun extractJsonNumber(json: String, keys: List<String>): String? {
        for (key in keys) {
            val regex = Regex("\"$key\"\\s*:\\s*([0-9]+(?:\\.[0-9]{1,2})?)", RegexOption.IGNORE_CASE)
            val m = regex.find(json)
            if (m != null) {
                val parsed = parseAmountString(m.groupValues[1])
                if (parsed != null) return parsed
            }
        }
        return null
    }

    private fun extractJsonItems(json: String): List<String> {
        val match = Regex("\"(?:items|detalle|productos)\"\\s*:\\s*\\[([^\\]]+)\\]", RegexOption.IGNORE_CASE).find(json)
            ?: return emptyList()
        return Regex("\"([^\"]+)\"").findAll(match.groupValues[1])
            .map { it.groupValues[1].trim() }
            .filter { it.isNotEmpty() }
            .toList()
    }

    private fun matchCategory(text: String, categories: List<Category>): String? {
        val lower = text.lowercase(Locale.ROOT)
        val keywords = listOf(
            "aliment" to listOf("chifa", "restaurante", "pollo", "cafe", "café", "bodega", "mercado", "super", "comida", "almuerzo", "cena"),
            "salud" to listOf("farmacia", "botica", "clinica", "clínica", "hospital", "medicina", "salud"),
            "servicios" to listOf("luz", "agua", "internet", "movistar", "claro", "entel", "bitel", "gas", "telefono", "teléfono"),
            "transporte" to listOf("taxi", "uber", "didi", "bus", "metro", "combustible", "grifo", "peaje", "transporte")
        )
        for ((hint, words) in keywords) {
            if (words.any { lower.contains(it) }) {
                val found = categories.firstOrNull { it.isActive && it.name.lowercase(Locale.ROOT).contains(hint) }
                if (found != null) return found.id
            }
        }
        return null
    }
}
