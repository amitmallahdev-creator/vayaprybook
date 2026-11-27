package com.example.core.util

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToLong

object CurrencyUtils {
    private val indianLocale = Locale("en", "IN")

    fun formatInr(amount: Double, symbol: String = "₹", hidden: Boolean = false): String {
        if (hidden) return "$symbol ••••"
        val rounded = amount.roundToLong()
        val formatter = NumberFormat.getNumberInstance(indianLocale)
        return if (amount < 0) {
            "-$symbol${formatter.format(kotlin.math.abs(rounded))}"
        } else {
            "$symbol${formatter.format(rounded)}"
        }
    }

    fun formatPlainNumber(amount: Double): String {
        val rounded = amount.roundToLong()
        return rounded.toString()
    }
}
