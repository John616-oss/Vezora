package com.example.ocr

import android.content.Context
import android.net.Uri
import com.example.util.MoneyUtils
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class ExtractedReceiptData(
    val merchantName: String,
    val amountCentavos: Long?,
    val dateMillis: Long?,
    val rawText: String,
    val localImagePath: String
)

object ReceiptScannerProcessor {

    private val dateFormats = listOf(
        SimpleDateFormat("MM/dd/yyyy", Locale.US),
        SimpleDateFormat("MM-dd-yyyy", Locale.US),
        SimpleDateFormat("yyyy-MM-dd", Locale.US),
        SimpleDateFormat("dd/MM/yyyy", Locale.US),
        SimpleDateFormat("MMM dd, yyyy", Locale.US),
        SimpleDateFormat("MMM d, yyyy", Locale.US)
    ).onEach { it.isLenient = false }

    suspend fun copyToLocalReceiptsDir(context: Context, sourceUri: Uri): String = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "receipts").apply { mkdirs() }
        val target = File(dir, "receipt_${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            target.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: error("Unable to open selected receipt image.")
        target.absolutePath
    }

    suspend fun extractReceiptFromFile(context: Context, imageFile: File): ExtractedReceiptData {
        val image = InputImage.fromFilePath(context, Uri.fromFile(imageFile))
        val rawText = recognizeText(image)
        return parseReceiptText(rawText, imageFile.absolutePath)
    }

    private suspend fun recognizeText(image: InputImage): String = suspendCancellableCoroutine { cont ->
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        recognizer.process(image)
            .addOnSuccessListener { visionText ->
                if (cont.isActive) cont.resume(visionText.text)
            }
            .addOnFailureListener { ex ->
                if (cont.isActive) cont.resumeWithException(ex)
            }
    }

    fun parseReceiptText(rawText: String, localImagePath: String): ExtractedReceiptData {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }

        val merchant = lines.firstOrNull { line ->
            val upper = line.uppercase(Locale.US)
            line.length >= 3 &&
                line.any { it.isLetter() } &&
                !upper.contains("OFFICIAL RECEIPT") &&
                !upper.contains("SALES INVOICE") &&
                !upper.startsWith("TIN") &&
                !upper.startsWith("VAT") &&
                !upper.startsWith("DATE") &&
                !upper.startsWith("TEL")
        } ?: "Scanned Receipt"

        val amountCentavos = extractTotalAmountCentavos(lines)
        val dateMillis = extractDateMillis(lines)

        return ExtractedReceiptData(
            merchantName = merchant.take(60),
            amountCentavos = amountCentavos,
            dateMillis = dateMillis,
            rawText = rawText,
            localImagePath = localImagePath
        )
    }

    private fun extractTotalAmountCentavos(lines: List<String>): Long? {
        val amountRegex = Regex("""(?:₱|PHP|P)?\s*([0-9]{1,3}(?:,[0-9]{3})*(?:\.[0-9]{2})|[0-9]+(?:\.[0-9]{2}))""")
        val totalKeywords = listOf("GRAND TOTAL", "AMOUNT DUE", "TOTAL DUE", "TOTAL AMOUNT", "NET AMOUNT", "TOTAL")

        // Pass 1: Look for lines containing TOTAL / AMOUNT DUE keywords
        for (idx in lines.indices.reversed()) {
            val upper = lines[idx].uppercase(Locale.US)
            if (totalKeywords.any { upper.contains(it) } && !upper.contains("SUBTOTAL") && !upper.contains("VAT")) {
                val match = amountRegex.findAll(lines[idx]).lastOrNull()
                val parsed = match?.groupValues?.getOrNull(1)?.let { MoneyUtils.parseToCentavos(it) }
                if (parsed != null && parsed > 0L) return parsed

                // Sometimes total amount is on the next line
                if (idx + 1 < lines.size) {
                    val nextMatch = amountRegex.findAll(lines[idx + 1]).lastOrNull()
                    val nextParsed = nextMatch?.groupValues?.getOrNull(1)?.let { MoneyUtils.parseToCentavos(it) }
                    if (nextParsed != null && nextParsed > 0L) return nextParsed
                }
            }
        }

        // Pass 2: Fallback to largest valid decimal currency figure on the receipt
        val allCandidates = lines.flatMap { line ->
            amountRegex.findAll(line).mapNotNull { MoneyUtils.parseToCentavos(it.groupValues[1]) }.toList()
        }.filter { it in 100L..50_000_000L }

        return allCandidates.maxOrNull()
    }

    private fun extractDateMillis(lines: List<String>): Long? {
        val dateRegex = Regex("""(\b\d{1,2}[/-]\d{1,2}[/-]\d{4}\b|\b\d{4}-\d{2}-\d{2}\b|\b[A-Za-z]{3}\s+\d{1,2},\s*\d{4}\b)""")
        for (line in lines) {
            val match = dateRegex.find(line)?.value ?: continue
            for (fmt in dateFormats) {
                try {
                    val parsed = fmt.parse(match)
                    if (parsed != null) return parsed.time
                } catch (_: Exception) {
                }
            }
        }
        return null
    }
}
