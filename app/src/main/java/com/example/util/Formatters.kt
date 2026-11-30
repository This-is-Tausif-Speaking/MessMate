package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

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
        val roundedHalf = (value * 2.0).roundToInt() / 2.0
        return if (abs(roundedHalf - roundedHalf.toLong().toDouble()) < 0.01) {
            roundedHalf.toLong().toString()
        } else {
            String.format(Locale.US, "%.1f", roundedHalf)
        }
    }

    fun formatCurrency(amount: Double): String {
        val rounded = (amount * 100.0).roundToInt() / 100.0
        return if (abs(rounded - rounded.toLong().toDouble()) < 0.01) {
            String.format(Locale.US, "৳%,d", rounded.toLong())
        } else {
            String.format(Locale.US, "৳%,.2f", rounded)
        }
    }

    fun formatRate(rate: Double): String = String.format(Locale.US, "৳%.2f", rate)
}
