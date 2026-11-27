package com.example.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Formatters {
    private val cdfSymbols = DecimalFormatSymbols(Locale.FRANCE).apply {
        groupingSeparator = ' '
    }
    private val cdfFormat = DecimalFormat("#,##0", cdfSymbols)
    private val dateTimeFormat = SimpleDateFormat("dd MMM yyyy • HH:mm", Locale.FRENCH)
    private val timeFormat = SimpleDateFormat("HH:mm", Locale.FRENCH)

    fun formatCdf(amount: Long): String = "${cdfFormat.format(amount)} CDF"

    fun formatDateTime(epochMs: Long): String = dateTimeFormat.format(Date(epochMs))

    fun formatTime(epochMs: Long): String = timeFormat.format(Date(epochMs))
}
