package dev.vitasync.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.math.abs

enum class Kind(val title: String) {
    FOOD("Meal entry"), WATER("Water"), STEPS("Steps"), EXERCISE("Activity"),
    WEIGHT("Weight"), MEASUREMENT("Measurement"), SLEEP("Sleep"), CHECK_IN("Check-in"),
    JOURNAL("Journal"), CYCLE("Cycle"), HABIT("Habit"), DONE("Habit completion"),
    CUSTOM_FOOD("Custom food"), SAVED_MEAL("Saved meal"), RECIPE("Recipe")
}

data class Entry(
    val kind: Kind,
    val date: LocalDate,
    val name: String,
    val values: Map<String, Double> = emptyMap(),
    val note: String = "",
    val group: String = "",
    val children: List<Entry> = emptyList(),
    val id: String = UUID.randomUUID().toString(),
    val created: Long = System.currentTimeMillis(),
) {
    fun value(key: String) = values[key] ?: 0.0
}

enum class DashboardCard(val title: String) {
    MACROS("Nutrition"), MOVEMENT("Water and movement"), RECOVERY("Weight and sleep"),
    HABITS("Habits"), CHALLENGE("Challenge")
}

fun Settings.widgetWaterAllowed() = onboarded && !biometric
fun Settings.widgetHabitAllowed(id: String) = widgetWaterAllowed() && !privateWidgets && id in widgetHabits

val widgetWaterAmounts = listOf(150, 250, 350, 500, 750, 1000)

data class Settings(
    val name: String = "",
    val kcal: Int = 2000,
    val protein: Int = 75,
    val carbs: Int = 250,
    val fat: Int = 65,
    val fibre: Int = 28,
    val water: Int = 2000,
    val steps: Int = 8000,
    val startingWeight: Double? = null,
    val goalWeight: Double? = null,
    val challengeStart: LocalDate? = null,
    val challengeTitle: String = "90 days of small steps",
    val reminderHours: Int = 0,
    val cycleEnabled: Boolean = false,
    val privateWidgets: Boolean = true,
    val secureScreen: Boolean = false,
    val biometric: Boolean = false,
    val theme: String = "System",
    val onboarded: Boolean = false,
    val dashboardOrder: List<DashboardCard> = DashboardCard.entries.toList(),
    val hiddenDashboardCards: Set<DashboardCard> = emptySet(),
    val widgetWaterMl: Int = 250,
    val widgetHabits: Set<String> = emptySet(),
    val sleepHours: Double = 8.0,
    val favoriteFoods: Set<String> = emptySet(),
)

val nutrients = linkedMapOf("kcal" to "Calories", "protein" to "Protein", "carbs" to "Carbs", "fat" to "Fat", "fibre" to "Fibre")
val meals = listOf("Breakfast", "Lunch", "Dinner", "Snacks")

data class Food(val name: String, val grams: Double, val nutrients: Map<String, Double>, val recipePortion: Boolean = false) {
    val servingUnits: Map<String, Double> get() = if (recipePortion) mapOf("g" to 1.0, "serving" to grams) else when (name) {
        "Roti" -> linkedMapOf("g" to 1.0, "roti (~35 g)" to 35.0)
        "Idli" -> linkedMapOf("g" to 1.0, "idli (~40 g)" to 40.0)
        "Plain dosa" -> linkedMapOf("g" to 1.0, "dosa (~70 g)" to 70.0)
        "Cooked basmati rice" -> linkedMapOf("g" to 1.0, "cup (~160 g)" to 160.0)
        "Masala chai" -> linkedMapOf("g" to 1.0, "ml (~1 g per ml)" to 1.0, "cup (~150 g)" to 150.0)
        "Whole milk" -> linkedMapOf("g" to 1.0, "ml (~1.03 g per ml)" to 1.03, "cup (~244 g)" to 244.0)
        "Boiled egg" -> linkedMapOf("g" to 1.0, "egg (~50 g)" to 50.0)
        else -> mapOf("g" to 1.0)
    }

    fun servingGrams(quantity: Double, unit: String): Double? =
        servingUnits[unit]?.let { quantity * it }?.takeIf { it in 0.1..5000.0 }

    fun portion(serving: Double) = nutrients.mapValues { (_, amount) -> amount * serving / grams } + ("grams" to serving)
}
private fun food(name: String, kcal: Int, p: Double, c: Double, f: Double, fi: Double) =
    Food(name, 100.0, mapOf("kcal" to kcal.toDouble(), "protein" to p, "carbs" to c, "fat" to f, "fibre" to fi))

// Illustrative starter estimates per 100 g. Recipes and commercial servings can vary substantially.
val starterFoods = listOf(
    food("Idli", 145, 4.0, 29.0, 1.0, 1.0),
    food("Plain dosa", 175, 4.0, 28.0, 5.0, 1.5),
    food("Sambar", 68, 3.0, 9.0, 2.0, 2.1),
    food("Poha", 153, 3.0, 25.0, 4.5, 1.9),
    food("Upma", 160, 4.0, 25.0, 5.0, 2.0),
    food("Roti", 290, 9.0, 55.0, 4.0, 7.0),
    food("Cooked basmati rice", 130, 2.7, 28.0, 0.3, 0.4),
    food("Dal tadka", 112, 5.5, 15.0, 3.6, 4.0),
    food("Chana masala", 145, 6.4, 20.0, 4.5, 5.0),
    food("Rajma curry", 118, 6.0, 17.0, 3.4, 5.0),
    food("Palak paneer", 165, 8.5, 6.0, 12.0, 2.0),
    food("Chicken tikka", 165, 23.0, 3.0, 7.0, 0.5),
    food("Vegetable khichdi", 120, 4.0, 19.0, 3.3, 2.0),
    food("Plain curd", 63, 3.5, 4.7, 3.3, 0.0),
    food("Masala chai", 47, 1.3, 7.0, 1.5, 0.0),
    food("Banana", 89, 1.1, 23.0, 0.3, 2.6),
    food("Vegetable biryani", 157, 3.5, 24.0, 5.0, 2.0),
    food("Boiled egg", 155, 12.6, 1.1, 10.6, 0.0),
    food("Whole milk", 61, 3.2, 4.8, 3.3, 0.0),
    food("Tilapia, cooked", 128, 26.2, 0.0, 2.7, 0.0),
    food("Raw almonds", 579, 21.2, 21.6, 49.9, 12.5),
    food("Apple", 52, 0.3, 13.8, 0.2, 2.4),
)

fun recipeFood(name: String, ingredients: List<Entry>, servings: Int): Food {
    require(ingredients.isNotEmpty() && servings in 1..100)
    require(ingredients.all { it.kind == Kind.FOOD && it.value("grams") in 0.1..5000.0 })
    val grams = ingredients.sumOf { it.value("grams") } / servings
    val values = nutrients.keys.associateWith { key -> ingredients.sumOf { it.value(key) } / servings }
    return Food(name, grams, values, recipePortion = true)
}

class DaySummary(private val entries: List<Entry>) {
    fun nutrient(key: String) = entries.filter { it.kind == Kind.FOOD }.sumOf { it.value(key) }
    val water get() = entries.filter { it.kind == Kind.WATER }.sumOf { it.value("ml") }.toInt()
    val steps get() = entries.filter { it.kind == Kind.STEPS }.sumOf { it.value("steps") }.toInt()
    val exerciseMinutes get() = entries.filter { it.kind == Kind.EXERCISE }.sumOf { it.value("minutes") }.toInt()
}
data class TrendPoint(val date: LocalDate, val value: Double, val average: Double)

fun weightTrend(entries: List<Entry>, end: LocalDate, days: Int): List<TrendPoint> {
    val weights = entries.filter { it.kind == Kind.WEIGHT && it.date <= end }.sortedBy { it.date }
    return weights.filter { it.date >= end.minusDays(days.toLong() - 1) }.map { entry ->
        val window = weights.filter { it.date <= entry.date && it.date >= entry.date.minusDays(6) }
        TrendPoint(entry.date, entry.value("kg"), window.map { it.value("kg") }.average())
    }
}

fun weightMilestones(start: Double, goal: Double, latest: Double): Int {
    val distance = goal - start
    if (distance == 0.0) return if (abs(latest - goal) < 0.05) 4 else 0
    return (((latest - start) / distance) * 4).coerceIn(0.0, 4.0).toInt()
}

fun streak(completed: Set<LocalDate>, today: LocalDate): Int {
    var date = if (today in completed) today else today.minusDays(1)
    var count = 0
    while (date in completed) {
        count++
        date = date.minusDays(1)
    }
    return count
}

fun challengeDay(start: LocalDate, date: LocalDate): Int =
    (ChronoUnit.DAYS.between(start, date) + 1).coerceIn(0, 90).toInt()
