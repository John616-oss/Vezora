package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.local.CategoryEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionTypes
import com.example.data.local.WalletEntity
import java.io.OutputStream

object CsvPdfExportHelper {

    fun buildTransactionsCsv(
        transactions: List<TransactionEntity>,
        categories: Map<Long, CategoryEntity>,
        wallets: Map<Long, WalletEntity>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("ID,Date,Type,Category,Wallet,TargetWallet,AmountPHP,Description,Notes")
        for (tx in transactions) {
            val dateStr = csvEscape(DateUtils.formatDateTime(tx.timestampMillis))
            val categoryName = csvEscape(categories[tx.categoryId]?.name ?: if (tx.type == TransactionTypes.TRANSFER) "Transfer" else "Uncategorized")
            val walletName = csvEscape(wallets[tx.walletId]?.name ?: "Wallet #${tx.walletId}")
            val targetName = csvEscape(tx.targetWalletId?.let { wallets[it]?.name } ?: "")
            val amountStr = MoneyUtils.centavosToBigDecimal(tx.amountCentavos).toPlainString()
            val desc = csvEscape(tx.description)
            val notes = csvEscape(tx.notes)
            sb.appendLine("${tx.id},$dateStr,${tx.type},$categoryName,$walletName,$targetName,$amountStr,$desc,$notes")
        }
        return sb.toString()
    }

    fun writeFinancialReportPdf(
        context: Context,
        outputStream: OutputStream,
        periodTitle: String,
        totalBalanceCentavos: Long,
        incomeCentavos: Long,
        expenseCentavos: Long,
        netWorthCentavos: Long,
        categoryBreakdown: List<Pair<String, Long>>,
        transactions: List<TransactionEntity>,
        categories: Map<Long, CategoryEntity>,
        wallets: Map<Long, WalletEntity>
    ) {
        val document = PdfDocument()
        val pageWidth = 595 // A4 width in points
        val pageHeight = 842 // A4 height in points

        val titlePaint = Paint().apply {
            color = Color.rgb(16, 27, 50)
            textSize = 22f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        val goldPaint = Paint().apply {
            color = Color.rgb(197, 164, 94)
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        val sectionPaint = Paint().apply {
            color = Color.rgb(16, 27, 50)
            textSize = 14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.rgb(45, 55, 72)
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            isAntiAlias = true
        }
        val incomePaint = Paint(bodyPaint).apply { color = Color.rgb(34, 150, 96) }
        val expensePaint = Paint(bodyPaint).apply { color = Color.rgb(210, 75, 75) }
        val headerBgPaint = Paint().apply { color = Color.rgb(16, 27, 50) }
        val dividerPaint = Paint().apply {
            color = Color.rgb(220, 224, 232)
            strokeWidth = 1f
        }

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas: Canvas = page.canvas

        // Header banner
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 90f, headerBgPaint)
        val headerTitlePaint = Paint(titlePaint).apply { color = Color.rgb(231, 199, 122) }
        val headerSubPaint = Paint(bodyPaint).apply { color = Color.rgb(170, 181, 200) }
        canvas.drawText("VEZORA FINANCIAL REPORT", 36f, 42f, headerTitlePaint)
        canvas.drawText("$periodTitle  •  Generated ${DateUtils.formatDate(System.currentTimeMillis())}", 36f, 66f, headerSubPaint)

        var y = 122f
        canvas.drawText("EXECUTIVE SUMMARY", 36f, y, goldPaint)
        y += 22f
        canvas.drawText("Total Wallet Balance: ${MoneyUtils.formatPhp(totalBalanceCentavos)}", 36f, y, sectionPaint)
        y += 20f
        canvas.drawText("Period Income: ${MoneyUtils.formatPhp(incomeCentavos)}", 36f, y, incomePaint)
        canvas.drawText("Period Expenses: ${MoneyUtils.formatPhp(expenseCentavos)}", 300f, y, expensePaint)
        y += 20f
        canvas.drawText("Net Cash Flow: ${MoneyUtils.formatPhp(incomeCentavos - expenseCentavos, includeSign = true)}", 36f, y, bodyPaint)
        canvas.drawText("Total Net Worth: ${MoneyUtils.formatPhp(netWorthCentavos)}", 300f, y, bodyPaint)
        y += 18f
        canvas.drawLine(36f, y, pageWidth - 36f, y, dividerPaint)
        y += 24f

        canvas.drawText("EXPENSE BREAKDOWN BY CATEGORY", 36f, y, goldPaint)
        y += 20f
        if (categoryBreakdown.isEmpty()) {
            canvas.drawText("No categorized expenses recorded for this period.", 36f, y, bodyPaint)
            y += 20f
        } else {
            for ((catName, amount) in categoryBreakdown.take(10)) {
                canvas.drawText(catName, 36f, y, bodyPaint)
                canvas.drawText(MoneyUtils.formatPhp(amount), 420f, y, expensePaint)
                y += 18f
            }
        }

        y += 10f
        canvas.drawLine(36f, y, pageWidth - 36f, y, dividerPaint)
        y += 24f
        canvas.drawText("TRANSACTIONS (${transactions.size})", 36f, y, goldPaint)
        y += 20f

        for (tx in transactions) {
            if (y > pageHeight - 50f) {
                document.finishPage(page)
                pageNumber++
                page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                y = 48f
            }
            val date = DateUtils.formatShortDate(tx.timestampMillis)
            val cat = categories[tx.categoryId]?.name ?: tx.type
            val wallet = wallets[tx.walletId]?.name ?: ""
            val lineText = "$date  |  ${tx.description.take(28)}  ($cat • $wallet)"
            val amountPaint = when (tx.type) {
                TransactionTypes.INCOME -> incomePaint
                TransactionTypes.EXPENSE -> expensePaint
                else -> bodyPaint
            }
            val prefix = when (tx.type) {
                TransactionTypes.INCOME -> "+"
                TransactionTypes.EXPENSE -> "-"
                else -> "↔"
            }
            canvas.drawText(lineText, 36f, y, bodyPaint)
            canvas.drawText("$prefix${MoneyUtils.formatPhp(tx.amountCentavos)}", 440f, y, amountPaint)
            y += 17f
        }

        document.finishPage(page)
        document.writeTo(outputStream)
        document.close()
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
