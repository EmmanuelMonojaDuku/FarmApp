package com.example.data.model

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

/**
 * Deterministic financial arithmetic using integer minor units (100 minor units = 1 major currency unit).
 * Avoids floating-point rounding drift across UGX, KES, TZS, and USD calculations.
 */
object MoneyMath {
    private val HUNDRED = BigDecimal(100)

    fun parseToMinorUnits(raw: String): Long? {
        val cleaned = raw.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        return runCatching {
            BigDecimal(cleaned)
                .multiply(HUNDRED)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
        }.getOrNull()
    }

    fun fromDouble(amount: Double): Long {
        if (!amount.isFinite()) return 0L
        return BigDecimal.valueOf(amount)
            .multiply(HUNDRED)
            .setScale(0, RoundingMode.HALF_UP)
            .toLong()
    }

    fun toMajorDouble(minorUnits: Long): Double {
        return BigDecimal.valueOf(minorUnits)
            .divide(HUNDRED, 2, RoundingMode.HALF_UP)
            .toDouble()
    }

    fun toMajorString(minorUnits: Long, decimals: Int = 2): String {
        return BigDecimal.valueOf(minorUnits)
            .divide(HUNDRED, decimals, RoundingMode.HALF_UP)
            .toPlainString()
    }

    fun multiplyQuantity(quantity: Int, unitPriceMinor: Long): Long {
        return quantity.toLong() * unitPriceMinor
    }

    fun computeTaxMinor(amountMinor: Long, taxRatePct: Int): Long {
        if (taxRatePct <= 0 || amountMinor <= 0) return 0L
        return BigDecimal.valueOf(amountMinor)
            .multiply(BigDecimal.valueOf(taxRatePct.toLong()))
            .divide(HUNDRED, 0, RoundingMode.HALF_UP)
            .toLong()
    }

    fun percentage(partMinor: Long, totalMinor: Long): Double {
        if (totalMinor == 0L) return 0.0
        return BigDecimal.valueOf(partMinor)
            .multiply(HUNDRED)
            .divide(BigDecimal.valueOf(totalMinor), 2, RoundingMode.HALF_UP)
            .toDouble()
    }

    fun effectiveMinor(transaction: FinancialTransactionEntity): Long {
        return if (transaction.amountMinor != 0L || transaction.amount == 0.0) {
            transaction.amountMinor
        } else {
            fromDouble(transaction.amount)
        }
    }

    fun formatMinor(minorUnits: Long, currency: String): String {
        val major = toMajorDouble(minorUnits)
        val formatted = NumberFormat.getNumberInstance(Locale.US).apply {
            maximumFractionDigits = if (currency == "USD") 2 else 0
            minimumFractionDigits = if (currency == "USD") 2 else 0
        }.format(major)
        return if (currency == "USD") "$$formatted" else "$currency $formatted"
    }
}
