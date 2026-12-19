package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object Formatters {
    fun currentMonthKey(): String {
        val cal = Calendar.getInstance()
        return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun currentDateStr(): String {
        val cal = Calendar.getInstance()
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun formatMonthLabel(monthKey: String): String {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
            val date = sdf.parse(monthKey) ?: return monthKey
            SimpleDateFormat("MMMM yyyy", Locale.US).format(date)
        } catch (_: Exception) {
            monthKey
        }
    }

    fun shiftMonthKey(monthKey: String, deltaMonths: Int): String {
        return try {
            val parts = monthKey.split("-")
            val year = parts[0].toInt()
            val month = parts[1].toInt() - 1
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, deltaMonths)
            }
            String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
        } catch (_: Exception) {
            currentMonthKey()
        }
    }

    fun daysInMonth(monthKey: String): List<String> {
        return try {
            val parts = monthKey.split("-")
            val year = parts[0].toInt()
            val month = parts[1].toInt() - 1
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, 1)
            }
            val maxDays = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            (1..maxDays).map { day ->
                String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, day)
            }
        } catch (_: Exception) {
            listOf(currentDateStr())
        }
    }

    fun formatShortDay(dateStr: String): String {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = sdf.parse(dateStr) ?: return dateStr
            SimpleDateFormat("dd MMM", Locale.US).format(date)
        } catch (_: Exception) {
            dateStr
        }
    }

    fun formatMealCount(value: Double): String {
        if (!value.isFinite()) return "0"
        val roundedHalfLong = (value * 2.0).roundToLong()
        return if (roundedHalfLong % 2L == 0L) {
            (roundedHalfLong / 2L).toString()
        } else {
            String.format(Locale.US, "%.1f", roundedHalfLong / 2.0)
        }
    }

    fun formatCurrency(amount: Double): String {
        if (!amount.isFinite()) return "৳0"
        val roundedPaisa = (amount * 100.0).roundToLong()
        val sign = if (roundedPaisa < 0L) "-" else ""
        val absPaisa = if (roundedPaisa == Long.MIN_VALUE) Long.MAX_VALUE else abs(roundedPaisa)
        return if (absPaisa % 100L == 0L) {
            String.format(Locale.US, "%s৳%,d", sign, absPaisa / 100L)
        } else {
            String.format(Locale.US, "%s৳%,.2f", sign, absPaisa / 100.0)
        }
    }

    fun formatRate(rate: Double): String = String.format(Locale.US, "৳%.2f", rate)

    /** Rounds a money amount to 2 decimal places (paisa). */
    fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0

    /** True only for real calendar dates in YYYY-MM-DD form (rejects e.g. 2026-02-31). */
    fun isValidDateStr(dateStr: String): Boolean {
        if (!dateStr.matches(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$"))) return false
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            sdf.parse(dateStr) != null
        } catch (_: Exception) {
            false
        }
    }

    /** True when [dateStr] is a valid date that falls inside [monthKey] (YYYY-MM). */
    fun isDateInMonth(dateStr: String, monthKey: String): Boolean =
        isValidDateStr(dateStr) && dateStr.startsWith("$monthKey-")

    /** Keeps only digits plus at most one decimal point with up to 2 fraction digits. */
    fun sanitizeAmountInput(raw: String): String {
        val filtered = raw.filter { it.isDigit() || it == '.' }
        val firstDot = filtered.indexOf('.')
        if (firstDot < 0) return filtered.take(7)
        val whole = filtered.substring(0, firstDot).take(7)
        val fraction = filtered.substring(firstDot + 1).filter { it.isDigit() }.take(2)
        return "$whole.$fraction"
    }
}
