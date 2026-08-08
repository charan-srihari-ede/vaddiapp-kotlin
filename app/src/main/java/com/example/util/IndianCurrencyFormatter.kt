package com.example.util

import java.text.NumberFormat
import java.util.Locale

/**
 * Universal formatting function that wraps java.text.NumberFormat.getCurrencyInstance(java.util.Locale("en", "IN"))
 */
fun formatToIndianCurrency(amount: Double): String {
    return try {
        val formatter = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
        formatter.format(amount)
    } catch (e: Exception) {
        "₹${String.format("%.2f", amount)}"
    }
}

/**
 * Extension function for Double to format to Indian Currency format
 */
@JvmName("formatDoubleToIndianCurrency")
fun Double.formatToIndianCurrency(): String {
    return formatToIndianCurrency(this)
}

object IndianCurrencyFormatter {
    private val indianLocale = Locale("en", "IN")

    /**
     * Formats a raw numeric string to Indian Numbering System (e.g., 1,00,000)
     */
    fun formatString(input: String): String {
        val clean = input.replace(",", "").replace(" ", "")
        if (clean.isBlank()) return ""

        // Split decimal part if any
        val parts = clean.split(".")
        val integerPart = parts[0]
        val decimalPart = if (parts.size > 1) "." + parts[1].take(2) else ""

        val doubleVal = integerPart.toDoubleOrNull() ?: return input
        val numberFormat = NumberFormat.getNumberInstance(indianLocale)
        val formattedInt = numberFormat.format(doubleVal)

        return formattedInt + decimalPart
    }

    /**
     * Clean formatting to double string
     */
    fun cleanToDouble(formatted: String): Double {
        val clean = formatted.replace(",", "").replace(" ", "")
        return clean.toDoubleOrNull() ?: 0.0
    }

    /**
     * Universal currency formatting with ₹ symbol
     */
    fun formatCurrency(amount: Double): String {
        return formatToIndianCurrency(amount)
    }
}

