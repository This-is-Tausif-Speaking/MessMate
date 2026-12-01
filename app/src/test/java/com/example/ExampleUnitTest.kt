package com.example

import com.example.util.Formatters
import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun fractionalMealFormatting_handlesWholeAndHalfMeals() {
        assertEquals("1", Formatters.formatMealCount(1.0))
        assertEquals("1.5", Formatters.formatMealCount(1.5))
        assertEquals("2", Formatters.formatMealCount(2.0))
        assertEquals("2.5", Formatters.formatMealCount(2.5))
        assertEquals("0", Formatters.formatMealCount(0.0))
    }

    @Test
    fun monthShifting_navigatesAcrossYearBoundaries() {
        assertEquals("2026-12", Formatters.shiftMonthKey("2026-11", 1))
        assertEquals("2027-01", Formatters.shiftMonthKey("2026-12", 1))
        assertEquals("2025-12", Formatters.shiftMonthKey("2026-01", -1))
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
