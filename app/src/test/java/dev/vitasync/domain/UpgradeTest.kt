package dev.vitasync.domain

import java.time.LocalDate
import java.time.ZoneId
import java.time.Duration
import dev.vitasync.ui.healthDayBounds
import org.junit.Assert.*
import org.junit.Test

class UpgradeTest {
    @Test fun householdVolumeAndGramConversionsUseMass() {
        val roti = starterFoods.single { it.name == "Roti" }
        val milk = starterFoods.single { it.name == "Whole milk" }
        assertEquals(70.0, roti.servingGrams(2.0, "roti (~35 g)")!!, .001)
        assertEquals(257.5, milk.servingGrams(250.0, "ml (~1.03 g per ml)")!!, .001)
        assertEquals(203.0, roti.portion(70.0).getValue("kcal"), .001)
        assertNull(roti.servingGrams(2.0, "ml"))
        assertNull(roti.servingGrams(Double.NaN, "g"))
    }

    @Test fun recipeSnapshotsScalePerServingAndRetainFibre() {
        val date = LocalDate.of(2026, 1, 1)
        val ingredients = listOf(
            Entry(Kind.FOOD, date, "A", mapOf("grams" to 300.0, "kcal" to 480.0, "fibre" to 10.0)),
            Entry(Kind.FOOD, date, "B", mapOf("grams" to 100.0, "kcal" to 120.0, "protein" to 20.0)))
        val recipe = recipeFood("Sample", ingredients, 4)
        assertEquals(100.0, recipe.grams, .001)
        assertEquals(5.0, recipe.nutrients.getValue("protein"), .001)
        assertEquals(2.5, recipe.nutrients.getValue("fibre"), .001)
        assertEquals(75.0, recipe.portion(recipe.servingGrams(.5, "serving")!!).getValue("kcal"), .001)
    }

    @Test fun healthDayBoundariesRespectLocalMidnightAndDaylightSavings() {
        val (start, end) = healthDayBounds(LocalDate.of(2026, 3, 8), ZoneId.of("America/New_York"))
        assertEquals(23L, Duration.between(start, end).toHours())
        val (utcStart, utcEnd) = healthDayBounds(LocalDate.of(2026, 3, 8), ZoneId.of("Asia/Kolkata"))
        assertEquals(24L, Duration.between(utcStart, utcEnd).toHours())
    }

    @Test fun widgetActionsRequireAppropriatePrivacyAndSelection() {
        val allowed = Settings(onboarded = true, privateWidgets = false, widgetHabits = setOf("sample"))
        assertTrue(allowed.widgetWaterAllowed())
        assertTrue(allowed.widgetHabitAllowed("sample"))
        assertFalse(allowed.widgetHabitAllowed("other"))
        assertFalse(allowed.copy(privateWidgets = true).widgetHabitAllowed("sample"))
        assertFalse(allowed.copy(biometric = true).widgetWaterAllowed())
        assertFalse(allowed.copy(biometric = true).widgetHabitAllowed("sample"))
        assertFalse(allowed.copy(onboarded = false).widgetWaterAllowed())
    }
}
