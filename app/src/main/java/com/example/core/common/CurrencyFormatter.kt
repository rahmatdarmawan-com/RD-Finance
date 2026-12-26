package com.example.core.common

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

/**
 * Strict integer-Rupiah formatting and safe parsing utilities.
 * Never uses Float or Double for money storage or arithmetic.
 */
object CurrencyFormatter {
    const val MAX_SAFE_IDR_AMOUNT: Long = 9_999_999_999_999L // ~Rp9,99 kuadriliun — prevents Long overflow in sums

    private val idSymbols = DecimalFormatSymbols(Locale("in", "ID")).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }

    private fun formatter(): DecimalFormat = DecimalFormat("#,##0", idSymbols)

    fun formatIdr(amountMinor: Long, hidden: Boolean = false, showPlus: Boolean = false): String {
        if (hidden) return "Rp ••••••"
        val formatted = formatter().format(abs(amountMinor))
        return when {
            amountMinor < 0 -> "-Rp$formatted"
            showPlus && amountMinor > 0 -> "+Rp$formatted"
            else -> "Rp$formatted"
        }
    }

    fun formatPlainGrouped(amountMinor: Long): String {
        return formatter().format(abs(amountMinor))
    }

    /**
     * Parses user input containing digits (and optional dots/commas/Rp prefix) into integer Rupiah.
     * Returns null if blank, invalid, non-positive (when requirePositive = true), or exceeds safe cap.
     */
    fun parseIdrInput(raw: String, requirePositive: Boolean = true): Long? {
        val cleaned = raw.filter { it.isDigit() }
        if (cleaned.isEmpty()) return null
        val value = cleaned.toLongOrNull() ?: return null
        if (value > MAX_SAFE_IDR_AMOUNT) return null
        if (requirePositive && value <= 0L) return null
        return value
    }

    fun sanitizeDigitsOnly(raw: String): String {
        val digits = raw.filter { it.isDigit() }.trimStart('0')
        return if (digits.length > 13) digits.take(13) else digits
    }
}

object DateUtilsId {
    private val idLocale = Locale("in", "ID")

    fun currentYearMonth(timeZone: TimeZone = TimeZone.getDefault()): String {
        val cal = Calendar.getInstance(timeZone)
        return String.format(
            Locale.US,
            "%04d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1
        )
    }

    fun yearMonthFromUtc(epochMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = epochMillis }
        return String.format(
            Locale.US,
            "%04d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1
        )
    }

    fun shiftYearMonth(yearMonth: String, deltaMonths: Int): String {
        val parts = yearMonth.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: 2026
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month, 1)
            add(Calendar.MONTH, deltaMonths)
        }
        return String.format(
            Locale.US,
            "%04d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1
        )
    }

    /** Returns inclusive start and exclusive end epoch millis in UTC for a local-timezone month. */
    fun monthBoundsUtc(yearMonth: String, timeZone: TimeZone = TimeZone.getDefault()): Pair<Long, Long> {
        val parts = yearMonth.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: 2026
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1
        val start = Calendar.getInstance(timeZone).apply {
            clear()
            set(year, month, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val end = Calendar.getInstance(timeZone).apply {
            clear()
            set(year, month, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MONTH, 1)
        }.timeInMillis
        return start to end
    }

    fun formatMonthLabel(yearMonth: String): String {
        val parts = yearMonth.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return yearMonth
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month, 1)
        }
        return SimpleDateFormat("MMMM yyyy", idLocale).format(cal.time)
    }

    fun formatDateShort(epochMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        return SimpleDateFormat("dd MMM yyyy", idLocale).apply {
            this.timeZone = timeZone
        }.format(Date(epochMillis))
    }

    fun formatDateHeader(epochMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        return SimpleDateFormat("EEEE, dd MMMM yyyy", idLocale).apply {
            this.timeZone = timeZone
        }.format(Date(epochMillis))
    }

    fun formatDateTime(epochMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        return SimpleDateFormat("dd MMM yyyy, HH:mm", idLocale).apply {
            this.timeZone = timeZone
        }.format(Date(epochMillis))
    }

    fun formatIsoDate(epochMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            this.timeZone = timeZone
        }.format(Date(epochMillis))
    }

    fun formatDayKey(epochMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        return formatIsoDate(epochMillis, timeZone)
    }

    /** Converts UTC millis to Excel serial date (1900 date system with Lotus 1-2-3 leap year offset). */
    fun toExcelSerialDate(epochMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Double {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = epochMillis }
        val utcDayCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))
        }
        val daysSinceUnixEpoch = utcDayCal.timeInMillis / 86_400_000.0
        return daysSinceUnixEpoch + 25569.0
    }
}
