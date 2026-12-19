package com.example

import com.example.data.DailyMealEntry
import com.example.util.Formatters
import com.example.util.UpdateUrlValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun fractionalMealFormatting_handlesWholeAndHalfMeals() {
        assertEquals("1", Formatters.formatMealCount(1.0))
        assertEquals("1.5", Formatters.formatMealCount(1.5))
        assertEquals("2", Formatters.formatMealCount(2.0))
        assertEquals("2.5", Formatters.formatMealCount(2.5))
        assertEquals("0", Formatters.formatMealCount(0.0))
        assertEquals("0", Formatters.formatMealCount(Double.NaN))
    }

    @Test
    fun currencyFormatting_handlesNegativesAndLargeAmounts() {
        assertEquals("৳0", Formatters.formatCurrency(0.0))
        assertEquals("৳500", Formatters.formatCurrency(500.0))
        assertEquals("-৳500", Formatters.formatCurrency(-500.0))
        assertEquals("-৳125.50", Formatters.formatCurrency(-125.5))
        assertEquals("৳50,000,000", Formatters.formatCurrency(50_000_000.0))
        assertEquals("৳0", Formatters.formatCurrency(Double.POSITIVE_INFINITY))
    }

    @Test
    fun dateValidation_rejectsImpossibleDatesAndWrongMonth() {
        assertTrue(Formatters.isValidDateStr("2026-02-28"))
        assertFalse(Formatters.isValidDateStr("2026-02-30"))
        assertFalse(Formatters.isValidDateStr("2026-04-31"))
        assertTrue(Formatters.isDateInMonth("2026-12-19", "2026-12"))
        assertFalse(Formatters.isDateInMonth("2026-11-19", "2026-12"))
    }

    @Test
    fun updateUrlValidator_enforcesHttpsAllowlists() {
        assertTrue(
            UpdateUrlValidator.isAllowedApkUrl(
                "https://github.com/This-is-Tausif-Speaking/MessMate/releases/download/v2/app.apk"
            )
        )
        assertTrue(
            UpdateUrlValidator.isAllowedApkUrl(
                "https://objects.githubusercontent.com/github-production-release-asset/123/app.apk"
            )
        )
        assertFalse(
            UpdateUrlValidator.isAllowedApkUrl(
                "http://github.com/This-is-Tausif-Speaking/MessMate/releases/download/v2/app.apk"
            )
        )
        assertFalse(
            UpdateUrlValidator.isAllowedApkUrl(
                "https://github.com/evil-user/MessMate/releases/download/v2/app.apk"
            )
        )
        assertFalse(
            UpdateUrlValidator.isAllowedApkUrl(
                "https://evil.example/app.apk"
            )
        )
        assertTrue(UpdateUrlValidator.isAllowedAvatarUrl("https://lh3.googleusercontent.com/a/abc123"))
        assertFalse(UpdateUrlValidator.isAllowedAvatarUrl("https://tracker.example/pixel.png"))
        assertFalse(UpdateUrlValidator.isAllowedAvatarUrl("http://lh3.googleusercontent.com/a/abc123"))
    }

    @Test
    fun monthShifting_navigatesAcrossYearBoundaries() {
        assertEquals("2026-12", Formatters.shiftMonthKey("2026-11", 1))
        assertEquals("2027-01", Formatters.shiftMonthKey("2026-12", 1))
        assertEquals("2025-12", Formatters.shiftMonthKey("2026-01", -1))
    }

    @Test
    fun dailyMealEntryTotal_countsHalfMealsAsHalf() {
        assertEquals(0.0, DailyMealEntry().totalDayMeals, 0.0001)
        assertEquals(1.0, DailyMealEntry(regularMeals = 1.0).totalDayMeals, 0.0001)
        assertEquals(0.5, DailyMealEntry(halfMeals = 1.0).totalDayMeals, 0.0001)
        assertEquals(1.0, DailyMealEntry(halfMeals = 2.0).totalDayMeals, 0.0001)
        assertEquals(2.0, DailyMealEntry(guestMeals = 2.0).totalDayMeals, 0.0001)
        // regular + guest + half * 0.5
        val mixed = DailyMealEntry(regularMeals = 2.0, guestMeals = 1.0, halfMeals = 3.0)
        assertEquals(4.5, mixed.totalDayMeals, 0.0001)
        assertEquals("4.5", Formatters.formatMealCount(mixed.totalDayMeals))
    }

    @Test
    fun mealRateAndSettlementMath_computesPabeAndDibeAccurately() {
        val totalShopping = 4500.0
        val totalMeals = 75.0 // e.g., regular + half + guest meals
        val mealRate = totalShopping / totalMeals
        assertEquals(60.0, mealRate, 0.001)

        val memberAPaid = 2500.0
        val memberAMeals = 35.5
        val memberACost = memberAMeals * mealRate
        val memberANet = memberAPaid - memberACost
        assertEquals(2130.0, memberACost, 0.001)
        assertEquals(370.0, memberANet, 0.001) // Pabe 370
    }
}
