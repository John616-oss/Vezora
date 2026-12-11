package com.example.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object MoneyUtils {
    private val symbols = DecimalFormatSymbols(Locale.US).apply {
        groupingSeparator = ','
        decimalSeparator = '.'
    }

    private val currencyFormat = DecimalFormat("#,##0.00", symbols)
    private val wholeFormat = DecimalFormat("#,##0", symbols)

    /**
     * Converts a user-entered string (e.g., "1,250.50" or "99") into exact centavos
     * using BigDecimal to prevent IEEE-754 floating-point rounding bugs.
     */
    fun parseToCentavos(rawInput: String): Long? {
        val cleaned = rawInput.replace("₱", "")
            .replace("PHP", "", ignoreCase = true)
            .replace(",", "")
            .trim()
        if (cleaned.isEmpty()) return null
        return try {
            val decimal = BigDecimal(cleaned)
            if (decimal < BigDecimal.ZERO) return null
            decimal.movePointRight(2)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    fun centavosToBigDecimal(centavos: Long): BigDecimal {
        return BigDecimal.valueOf(centavos, 2)
    }

    fun formatPhp(
        centavos: Long,
        symbol: String = "₱",
        includeSign: Boolean = false
    ): String {
        val isNegative = centavos < 0
        val absDecimal = centavosToBigDecimal(kotlin.math.abs(centavos))
        val formatted = currencyFormat.format(absDecimal)
        return when {
            isNegative -> "-$symbol$formatted"
            includeSign && centavos > 0 -> "+$symbol$formatted"
            else -> "$symbol$formatted"
        }
    }

    fun formatCompactPhp(centavos: Long, symbol: String = "₱"): String {
        val absVal = kotlin.math.abs(centavos) / 100.0
        val sign = if (centavos < 0) "-" else ""
        return when {
            absVal >= 1_000_000.0 -> "$sign$symbol${String.format(Locale.US, "%.1fM", absVal / 1_000_000.0)}"
            absVal >= 10_000.0 -> "$sign$symbol${String.format(Locale.US, "%.1fK", absVal / 1_000.0)}"
            else -> "$sign$symbol${wholeFormat.format(kotlin.math.round(absVal).toLong())}"
        }
    }

    fun formatEditableAmount(centavos: Long): String {
        if (centavos <= 0L) return ""
        return centavosToBigDecimal(centavos).stripTrailingZeros().toPlainString()
    }

    fun calculatePercentage(partCentavos: Long, totalCentavos: Long): Float {
        if (totalCentavos <= 0L) return 0f
        return (partCentavos.toDouble() / totalCentavos.toDouble()).toFloat().coerceAtLeast(0f)
    }
}
