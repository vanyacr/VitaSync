package dev.vitasync.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WellnessTest {
    private val today = LocalDate.of(2026, 12, 3)

    @Test fun dayTotalsKeepTrackingTypesSeparate() {
        val food = starterFoods.first()
        val totals = DaySummary(listOf(
            Entry(Kind.FOOD, today, food.name, food.portion(200.0)),
            Entry(Kind.WATER, today, "Water", mapOf("ml" to 250.0)),
            Entry(Kind.WATER, today, "Water", mapOf("ml" to 500.0)),
            Entry(Kind.STEPS, today, "Steps", mapOf("steps" to 1750.0)),
            Entry(Kind.EXERCISE, today, "Walk", mapOf("minutes" to 30.0)),
            Entry(Kind.CUSTOM_FOOD, today, food.name, food.portion(100.0)),
        ))
        assertEquals(290.0, totals.nutrient("kcal"), 0.001)
        assertEquals(8.0, totals.nutrient("protein"), 0.001)
        assertEquals(750, totals.water)
        assertEquals(1750, totals.steps)
        assertEquals(30, totals.exerciseMinutes)
    }

    @Test fun movingAverageUsesCalendarDaysAndKeepsPrecedingWindow() {
        fun weight(daysAgo: Long, kg: Double) = Entry(Kind.WEIGHT, today.minusDays(daysAgo), "Weight", mapOf("kg" to kg))
        val data = listOf(weight(12, 90.0), weight(8, 72.0), weight(6, 70.0), weight(1, 69.0), weight(0, 68.0))
        val result = weightTrend(data, today, 7)
        assertEquals(3, result.size)
        assertEquals(232.0 / 3, result.first().average, 0.001)
        assertEquals(69.0, result.last().average, 0.001)
    }

    @Test fun streakToleratesUnfinishedCurrentDayAndBreaksAtGap() {
        assertEquals(2, streak(setOf(today.minusDays(1), today.minusDays(2), today.minusDays(4)), today))
        assertEquals(1, streak(setOf(today, today.minusDays(2)), today))
        assertEquals(0, streak(emptySet(), today))
    }

    @Test fun challengeAndMilestonesHaveBoundedProgress() {
        assertEquals(0, challengeDay(today, today.minusDays(1)))
        assertEquals(1, challengeDay(today, today))
        assertEquals(90, challengeDay(today, today.plusDays(100)))
        assertEquals(2, weightMilestones(80.0, 72.0, 76.0))
        assertEquals(2, weightMilestones(60.0, 68.0, 64.0))
        assertEquals(0, weightMilestones(80.0, 72.0, 82.0))
        assertTrue(weightTrend(emptyList(), today, 7).isEmpty())
    }
}
