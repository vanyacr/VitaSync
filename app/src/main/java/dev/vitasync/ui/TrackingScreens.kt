package dev.vitasync.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.vitasync.WellnessViewModel
import dev.vitasync.domain.*
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

@Composable
fun TodayScreen(settings: Settings, date: LocalDate, entries: List<Entry>, hydration: () -> Unit,
    nutrition: () -> Unit, activity: () -> Unit, wellness: () -> Unit) {
    val totals = DaySummary(entries.filter { it.date == date })
    val calories = totals.nutrient("kcal").roundToInt()
    val colors = MaterialTheme.colorScheme
    Panel(Modifier.fillMaxWidth(), colors.primaryContainer, colors.onPrimaryContainer) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(if (settings.name.isBlank()) "Your daily rhythm" else "Hello, " + settings.name,
                    style = MaterialTheme.typography.headlineMedium)
                Text(calories.toString() + " of " + settings.kcal + " kcal logged")
                TextButton(onClick = nutrition, contentPadding = PaddingValues(0.dp)) { Text("View nutrition") }
            }
            Ring(calories.toFloat() / settings.kcal, (100f * calories / settings.kcal).roundToInt().toString() + "%")
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        DashboardMetric("Water", totals.water, settings.water, "ml", Modifier.weight(1f), hydration, true)
        DashboardMetric("Steps", totals.steps, settings.steps, "", Modifier.weight(1f), activity)
    }
    Panel(Modifier.fillMaxWidth()) {
        Section("Protein", "Nutrition", nutrition)
        Text(totals.nutrient("protein").pretty() + " / " + settings.protein + " g")
        SlimBar((totals.nutrient("protein") / settings.protein).toFloat())
    }
    ChallengePanel(settings, date, entries, wellness)
}

@Composable
private fun DashboardMetric(title: String, value: Int, target: Int, unit: String, modifier: Modifier,
    open: () -> Unit, lavender: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Panel(modifier, if (lavender) colors.secondaryContainer else colors.surface,
        if (lavender) colors.onSecondaryContainer else colors.onSurface) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(value.toString(), style = MaterialTheme.typography.headlineMedium)
        Text(("of " + target + " " + unit).trim(), style = MaterialTheme.typography.bodySmall)
        SlimBar(value.toFloat() / target)
        TextButton(onClick = open, contentPadding = PaddingValues(0.dp)) { Text("View " + title.lowercase()) }
    }
}

@Composable
fun HydrationScreen(settings: Settings, date: LocalDate, entries: List<Entry>, model: WellnessViewModel,
    add: (Kind, String) -> Unit, edit: (Entry) -> Unit) {
    val drinks = entries.filter { it.date == date && it.kind == Kind.WATER }
    val total = DaySummary(drinks).water
    Panel(Modifier.fillMaxWidth(), MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Daily hydration", style = MaterialTheme.typography.titleMedium)
                Text(total.toString() + " ml", style = MaterialTheme.typography.headlineMedium)
                Text("Daily target " + settings.water + " ml")
            }
            Ring(total.toFloat() / settings.water, (100f * total / settings.water).roundToInt().toString() + "%")
        }
    }
    Panel(Modifier.fillMaxWidth()) {
        Section("Add water", "Custom") { add(Kind.WATER, "") }
        listOf(listOf(150, 250), listOf(500, 1000)).forEach { amounts ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                amounts.forEach { amount ->
                    OutlinedButton(onClick = { model.save(Entry(Kind.WATER, date, "Water", mapOf("ml" to amount.toDouble()))) },
                        modifier = Modifier.weight(1f)) { Text("+" + amount + " ml") }
                }
            }
        }
        if (drinks.isNotEmpty()) TextButton(onClick = { model.undoWater(date) }) { Text("Undo latest water entry") }
    }
    Panel(Modifier.fillMaxWidth()) {
        Section("Water history")
        if (drinks.isEmpty()) Empty("Any drinks you add for this date will appear here.")
        drinks.forEach { EntryRow(it, it.value("ml").pretty() + " ml") { edit(it) } }
    }
}

@Composable
fun ActivityScreen(settings: Settings, date: LocalDate, entries: List<Entry>, add: (Kind, String) -> Unit, edit: (Entry) -> Unit) {
    val activity = entries.filter { it.kind == Kind.EXERCISE || it.kind == Kind.STEPS }
    val day = activity.filter { it.date == date }
    val week = activity.filter { it.date <= date && it.date >= date.minusDays(6) }
    val daily = DaySummary(day)
    val weekly = DaySummary(week)
    Panel(Modifier.fillMaxWidth(), MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer) {
        Section("Movement")
        Text(daily.steps.toString() + " steps", style = MaterialTheme.typography.headlineMedium)
        SlimBar(daily.steps.toFloat() / settings.steps)
        Text(settings.steps.toString() + " step goal · " + daily.exerciseMinutes + " active min")
        Text("Past 7 days · " + weekly.steps + " steps · " + weekly.exerciseMinutes + " active min")
    }
    Panel(Modifier.fillMaxWidth()) {
        Section("Log movement")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { add(Kind.STEPS, "") }) { Text("Add steps") }
            OutlinedButton(onClick = { add(Kind.EXERCISE, "Workout") }) { Text("Workout") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { add(Kind.EXERCISE, "Morning walk") }) { Text("Morning walk") }
            OutlinedButton(onClick = { add(Kind.EXERCISE, "Evening walk") }) { Text("Evening walk") }
        }
    }
    Panel(Modifier.fillMaxWidth()) {
        Section("Activity log")
        if (day.isEmpty()) Empty("Log steps, walks, or a workout to see the day’s activity.")
        day.forEach { entry ->
            val detail = if (entry.kind == Kind.STEPS) entry.value("steps").pretty() + " steps"
                else entry.group + " · " + entry.value("minutes").pretty() + " min"
            EntryRow(entry, detail) { edit(entry) }
        }
    }
}

@Composable
fun ProgressScreen(settings: Settings, date: LocalDate, entries: List<Entry>, add: (Kind, String) -> Unit, edit: (Entry) -> Unit) {
    var range by rememberSaveable { mutableIntStateOf(7) }
    val weights = entries.filter { it.kind == Kind.WEIGHT && it.date <= date }
    val latest = weights.firstOrNull()
    val start = settings.startingWeight ?: weights.lastOrNull()?.value("kg")
    val goal = settings.goalWeight
    Panel(Modifier.fillMaxWidth(), MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer) {
        Section("Weight", "Log weight") { add(Kind.WEIGHT, "") }
        Text(latest?.value("kg")?.pretty()?.plus(" kg") ?: "Start with one check-in", style = MaterialTheme.typography.headlineMedium)
        if (latest != null && start != null) Text((latest.value("kg") - start).pretty() + " kg from starting weight")
        if (latest != null && start != null && goal != null) {
            val achieved = weights.maxOfOrNull { weightMilestones(start, goal, it.value("kg")) } ?: 0
            SlimBar(achieved / 4f)
            Text(achieved.toString() + " of 4 milestones reached · Goal " + goal.pretty() + " kg")
        }
    }
    Panel(Modifier.fillMaxWidth()) {
        Section("Weight trend")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = range == 7, onClick = { range = 7 }, label = { Text("7 days") })
            FilterChip(selected = range == 30, onClick = { range = 30 }, label = { Text("30 days") })
        }
        val points = weightTrend(entries, date, range)
        if (points.isEmpty()) Empty("Weight check-ins for this period will appear here.")
        else key(date, range, points.size) { WeightChart(points, date, range) }
    }
    Panel(Modifier.fillMaxWidth()) {
        Section("Measurements", "Add") { add(Kind.MEASUREMENT, "") }
        val measurements = entries.filter { it.kind == Kind.MEASUREMENT && it.date <= date }.take(12)
        if (measurements.isEmpty()) Empty("Track waist, hip, or another measurement in centimetres.")
        measurements.forEach { EntryRow(it, it.date.displayDate() + " · " + it.value("cm").pretty() + " cm") { edit(it) } }
    }
    if (weights.isNotEmpty()) Panel(Modifier.fillMaxWidth()) {
        Section("Weight history")
        weights.take(range).forEach { EntryRow(it, it.date.displayDate() + " · " + it.value("kg").pretty() + " kg") { edit(it) } }
    }
}

@Composable
private fun WeightChart(points: List<TrendPoint>, date: LocalDate, range: Int) {
    var selected by rememberSaveable { mutableFloatStateOf(points.lastIndex.toFloat()) }
    val index = selected.roundToInt().coerceIn(points.indices)
    val point = points[index]
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.tertiary
    Text(point.date.displayDate() + " · " + point.value.pretty() + " kg")
    Text("7-day average · " + point.average.pretty() + " kg", color = secondary)
    val min = points.minOf { minOf(it.value, it.average) } - 0.25
    val span = points.maxOf { maxOf(it.value, it.average) } - min + 0.25
    val from = date.minusDays(range.toLong() - 1)
    Canvas(Modifier.fillMaxWidth().height(128.dp).padding(horizontal = 6.dp)) {
        fun coordinate(item: TrendPoint, amount: Double): Offset {
            val x = ChronoUnit.DAYS.between(from, item.date).toFloat() / (range - 1) * size.width
            val y = size.height * (1f - ((amount - min) / span).toFloat())
            return Offset(x, y)
        }
        points.zipWithNext().forEach { (a, b) ->
            drawLine(secondary, coordinate(a, a.average), coordinate(b, b.average), 2.dp.toPx(), StrokeCap.Round)
            drawLine(primary, coordinate(a, a.value), coordinate(b, b.value), 3.dp.toPx(), StrokeCap.Round)
        }
        points.forEachIndexed { i, item ->
            drawCircle(primary, (if (i == index) 6.dp else 3.dp).toPx(), coordinate(item, item.value))
        }
    }
    if (points.size > 1) Slider(value = selected, onValueChange = { selected = it },
        valueRange = 0f..points.lastIndex.toFloat(), steps = (points.size - 2).coerceAtLeast(0),
        modifier = Modifier.fillMaxWidth())
}

@Composable
fun WellnessScreen(settings: Settings, date: LocalDate, entries: List<Entry>, model: WellnessViewModel,
    add: (Kind, String) -> Unit, edit: (Entry) -> Unit) {
    ChallengePanel(settings, date, entries)
    Panel(Modifier.fillMaxWidth()) {
        Section("Check in")
        listOf(Kind.SLEEP, Kind.CHECK_IN, Kind.JOURNAL, Kind.CYCLE).filter { it != Kind.CYCLE || settings.cycleEnabled }
            .forEach { kind ->
                val records = entries.filter { it.date == date && it.kind == kind }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(kind.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    if (records.isEmpty() || kind == Kind.JOURNAL) TextButton(onClick = { add(kind, "") }) { Text("Log") }
                }
                records.forEach { entry ->
                    val detail = when (kind) {
                        Kind.SLEEP -> entry.value("hours").pretty() + " h · Quality " + entry.value("quality").pretty() + "/5"
                        Kind.CHECK_IN -> "Mood " + entry.value("mood").pretty() + "/5 · Energy " + entry.value("energy").pretty() + "/5"
                        Kind.CYCLE -> entry.group + " · " + entry.note
                        else -> entry.note
                    }
                    EntryRow(entry, detail) { edit(entry) }
                }
            }
    }
    Panel(Modifier.fillMaxWidth()) {
        Section("Habits", "New habit") { add(Kind.HABIT, "") }
        val habits = entries.filter { it.kind == Kind.HABIT && it.date <= date }
        if (habits.isEmpty()) Empty("Add a small habit you’d like to make time for.")
        habits.forEach { habit ->
            val days = entries.filter { it.kind == Kind.DONE && it.group == habit.id }
            val completed = days.map { it.date }.toSet()
            val pastWeek = (0L..6L).map(date::minusDays).filter { it >= habit.date }
            val percent = (100f * pastWeek.count { it in completed } / pastWeek.size.coerceAtLeast(1)).roundToInt()
            EntryRow(habit, streak(completed, date).toString() + " day streak · " + percent + "% consistency this week") { edit(habit) }
            val calendarDays = (6L downTo 0L).map(date::minusDays)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                calendarDays.forEach { day ->
                    val record = days.firstOrNull { it.date == day }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Text(day.dayOfMonth.toString(), style = MaterialTheme.typography.labelSmall)
                        Checkbox(checked = record != null, enabled = day >= habit.date,
                            modifier = Modifier.semantics { contentDescription = habit.name + " on " + day.displayDate() },
                            onCheckedChange = {
                                if (record != null) model.delete(record)
                                else model.save(Entry(Kind.DONE, day, habit.name, group = habit.id))
                            })
                    }
                }
            }
        }
    }
}

@Composable
private fun ChallengePanel(settings: Settings, date: LocalDate, entries: List<Entry>, open: (() -> Unit)? = null) {
    Panel(Modifier.fillMaxWidth(), MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer) {
        val start = settings.challengeStart
        if (start == null) {
            Section("90-day challenge", if (open == null) null else "Wellness", open ?: {})
            Text("Set a start date under Settings whenever you’re ready.")
        } else {
            Section(settings.challengeTitle, if (open == null) null else "Wellness", open ?: {})
            val day = challengeDay(start, date)
            val end = minOf(date, start.plusDays(89))
            val tracked = entries.filter { it.date in start..end && it.kind !in setOf(Kind.CUSTOM_FOOD, Kind.SAVED_MEAL, Kind.HABIT) }
                .map { it.date }.distinct().size
            val logged = entries.any { it.date == date && it.kind !in setOf(Kind.CUSTOM_FOOD, Kind.SAVED_MEAL, Kind.HABIT) }
            Text(if (day == 0) "Starts " + start.displayDate() else "Day " + day + " of 90 · " + tracked + " days logged")
            SlimBar(tracked / 90f)
            Text(when {
                tracked >= 90 -> "90 check-ins. Take a moment to look back on your progress."
                tracked >= 60 -> "Milestone reached · 60 days logged"
                tracked >= 30 -> "Milestone reached · 30 days logged"
                tracked >= 7 -> "Milestone reached · 7 days logged"
                else -> "First milestone · 7 days logged"
            })
            if (date in start..end) Text(if (logged) "You made time to check in today." else "You can check in whenever it suits you.")
        }
    }
}
