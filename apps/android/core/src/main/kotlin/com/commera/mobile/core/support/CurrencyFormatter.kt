package com.commera.mobile.core.support

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Deterministic currency and number formatter matching iOS locale displays (e.g. INR -> ₹1,07,100.00,
 * USD -> $4,286.50, and compact product prices dropping `.00` when whole).
 */
object CurrencyFormatter {
    fun format(
        amount: Double,
        currencyCode: String,
        fractionDigits: Int = 2,
    ): String {
        val code = currencyCode.trim().uppercase(Locale.US).ifEmpty { "USD" }
        val symbol = symbolFor(code)
        val sign = if (amount < 0) "-" else ""
        if (code == "INR") {
            val rawFormat = NumberFormat.getNumberInstance(Locale.US).apply {
                isGroupingUsed = false
                minimumFractionDigits = fractionDigits
                maximumFractionDigits = fractionDigits
            }
            val formatted = formatIndianGrouping(rawFormat.format(abs(amount)))
            return "$sign$symbol$formatted"
        }
        val locale = localeFor(code)
        val numberFormat = NumberFormat.getNumberInstance(locale).apply {
            isGroupingUsed = true
            minimumFractionDigits = fractionDigits
            maximumFractionDigits = fractionDigits
        }
        return "$sign$symbol${numberFormat.format(abs(amount))}"
    }

    fun formatCompactPrice(amount: Double, currencyCode: String): String {
        val isWhole = abs(amount - amount.roundToLong().toDouble()) < 0.005
        return format(amount, currencyCode, fractionDigits = if (isWhole) 0 else 2)
    }

    fun formatInteger(value: Int): String =
        NumberFormat.getIntegerInstance(Locale.US).format(value)

    fun formatPercent(percentValue: Double, fractionDigits: Int = 2): String {
        val formatter = DecimalFormat("0.${"0".repeat(fractionDigits)}", DecimalFormatSymbols(Locale.US))
        return "${formatter.format(percentValue)}%"
    }

    private fun localeFor(code: String): Locale = when (code) {
        "INR" -> Locale.forLanguageTag("en-IN")
        "GBP" -> Locale.UK
        "EUR" -> Locale.GERMANY
        else -> Locale.US
    }

    /** Formats ASCII digits with 3,2,2,... Indian numbering groups deterministically across JDK/ICU versions. */
    private fun formatIndianGrouping(plainNumber: String): String {
        val dotIndex = plainNumber.indexOf('.')
        val integerPart = if (dotIndex >= 0) plainNumber.substring(0, dotIndex) else plainNumber
        val fractionPart = if (dotIndex >= 0) plainNumber.substring(dotIndex) else ""
        if (integerPart.length <= 3) return plainNumber

        val lastThree = integerPart.takeLast(3)
        val head = integerPart.dropLast(3)
        val groupedHead = head.reversed().chunked(2).joinToString(",").reversed()
        return "$groupedHead,$lastThree$fractionPart"
    }

    private fun symbolFor(code: String): String = when (code) {
        "INR" -> "₹"
        "USD" -> "$"
        "EUR" -> "€"
        "GBP" -> "£"
        "JPY" -> "¥"
        "AED" -> "AED "
        "AUD" -> "A$"
        "CAD" -> "CA$"
        "SGD" -> "S$"
        else -> runCatching { Currency.getInstance(code).getSymbol(Locale.US) }.getOrDefault("$code ")
    }
}
