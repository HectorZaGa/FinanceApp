// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.ocr

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.hectorzaga.financeapp.domain.model.Category
import com.hectorzaga.financeapp.domain.model.CurrencyCode
import com.hectorzaga.financeapp.domain.rules.ParsedReceipt
import com.hectorzaga.financeapp.domain.rules.ReceiptParser
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume
import kotlin.math.abs

object ReceiptOcrHelper {

    fun createTempReceiptUri(context: Context): Uri {
        val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
        // Limpiar capturas temporales viejas para no acumular espacio
        dir.listFiles()?.forEach { old ->
            if (System.currentTimeMillis() - old.lastModified() > 60 * 60 * 1000L) {
                old.delete()
            }
        }
        val file = File(dir, "receipt_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    suspend fun scanReceiptFromUri(
        context: Context,
        imageUri: Uri,
        categories: List<Category>,
        currency: CurrencyCode
    ): Result<ParsedReceipt> = runCatching {
        val image = InputImage.fromFilePath(context, imageUri)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val visionText = recognizeAsync(recognizer, image)
            val reconstructedLines = reconstructHorizontalRows(visionText)
            if (reconstructedLines.isEmpty()) {
                throw IllegalStateException("No se detectó texto legible en la imagen.")
            }
            ReceiptParser.parse(
                lines = reconstructedLines,
                categories = categories,
                currency = currency
            )
        } finally {
            recognizer.close()
        }
    }

    private suspend fun recognizeAsync(
        recognizer: com.google.mlkit.vision.text.TextRecognizer,
        image: InputImage
    ): Text = suspendCancellableCoroutine { cont ->
        recognizer.process(image)
            .addOnSuccessListener { result ->
                if (cont.isActive) cont.resume(result)
            }
            .addOnFailureListener { err ->
                if (cont.isActive) cont.cancel(err)
            }
    }

    /**
     * Agrupa líneas de ML Kit que comparten la misma fila horizontal (eje Y),
     * ordenándolas de izquierda a derecha para reconstruir correctamente tablas
     * de boletas/facturas (Producto a la izquierda + Precio a la derecha).
     */
    private fun reconstructHorizontalRows(visionText: Text): List<String> {
        data class PositionedLine(
            val text: String,
            val left: Int,
            val centerY: Int,
            val height: Int
        )

        val allLines = visionText.textBlocks.flatMap { block ->
            block.lines.mapNotNull { line ->
                val text = line.text.trim()
                val box = line.boundingBox
                if (text.isEmpty()) null
                else PositionedLine(
                    text = text,
                    left = box?.left ?: 0,
                    centerY = box?.centerY() ?: 0,
                    height = (box?.height() ?: 24).coerceAtLeast(12)
                )
            }
        }
        if (allLines.isEmpty()) return emptyList()

        val sortedByY = allLines.sortedBy { it.centerY }
        val rows = mutableListOf<MutableList<PositionedLine>>()

        for (line in sortedByY) {
            val matchingRow = rows.lastOrNull { row ->
                val avgY = row.map { it.centerY }.average()
                val avgH = row.map { it.height }.average()
                abs(line.centerY - avgY) <= avgH * 0.65
            }
            if (matchingRow != null) {
                matchingRow += line
            } else {
                rows += mutableListOf(line)
            }
        }

        return rows.map { row ->
            row.sortedBy { it.left }.joinToString("  ") { it.text }
        }
    }
}
