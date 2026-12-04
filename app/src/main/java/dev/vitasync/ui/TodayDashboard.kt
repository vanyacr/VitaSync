package dev.vitasync.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.vitasync.WellnessViewModel
import dev.vitasync.domain.*
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun TodayScreen(
    settings: Settings,
    date: LocalDate,
    entries: List<Entry>,
    model: WellnessViewModel,
    hydration: () -> Unit,
    nutrition: () -> Unit,
    activity: () -> Unit,
    progress: () -> Unit,
    wellness: () -> Unit,
    logWeight: () -> Unit,
) {
    val day = remember(entries, date) { entries.filter { it.date == date } }
    val totals = DaySummary(day)
    val calories = totals.nutrient("kcal").roundToInt()
    val colors = MaterialTheme.colorScheme
    var customizing by remember { mutableStateOf(false) }
    val order = settings.dashboardOrder

    Panel(Modifier.fillMaxWidth(), Color(0xFF214D3B), Color(0xFFF6F8EC)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (settings.name.isBlank()) "Your daily rhythm" else "Hello, " + settings.name,
                    style = MaterialTheme.typography.headlineMedium)
                Text(calories.toString() + " of " + settings.kcal + " kcal logged")
                val remaining = settings.kcal - calories
                Text(abs(remaining).toString() + if (remaining >= 0) " kcal remaining" else " kcal above target",
                    style = MaterialTheme.typography.labelLarge)
            }
            Ring(calories.toFloat() / settings.kcal,
                (100f * calories / settings.kcal).roundToInt().toString() + "%")
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(onClick = {
            model.save(Entry(Kind.WATER, date, "Water", mapOf("ml" to settings.widgetWaterMl.toDouble())))
        }, modifier = Modifier.weight(1f)) { Text("+" + settings.widgetWaterMl + " ml water") }
        OutlinedButton(onClick = logWeight, modifier = Modifier.weight(1f)) { Text("Log weight") }
    }
    Section("Daily summary", "Customize") { customizing = true }

    order.filterNot { it in settings.hiddenDashboardCards }.forEach { card ->
        when (card) {
            DashboardCard.MACROS -> Panel(Modifier.fillMaxWidth()) {
                Section("Nutrition", "Open diary", nutrition)
                val targets = listOf(settings.protein, settings.carbs, settings.fat, settings.fibre)
                nutrients.entries.drop(1).forEachIndexed { index, (key, label) ->
                    val value = totals.nutrient(key)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(label)
                        Text(value.pretty() + " / " + targets[index] + " g")
                    }
                    SlimBar((value / targets[index]).toFloat())
                }
            }
            DashboardCard.MOVEMENT -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DailyTile("Water", totals.water.toString() + " ml", "Goal " + settings.water + " ml",
                    totals.water.toFloat() / settings.water, "View water", hydration, Modifier.weight(1f),
                    colors.secondaryContainer, colors.onSecondaryContainer)
                DailyTile("Movement", totals.steps.toString() + " steps", totals.exerciseMinutes.toString() + " active min",
                    totals.steps.toFloat() / settings.steps, "View activity", activity, Modifier.weight(1f))
            }
            DashboardCard.RECOVERY -> {
                val latest = entries.firstOrNull { it.kind == Kind.WEIGHT && it.date <= date }
                val sleep = day.firstOrNull { it.kind == Kind.SLEEP }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DailyTile("Latest weight", latest?.value("kg")?.pretty()?.plus(" kg") ?: "—",
                        latest?.date?.displayDate() ?: "No weigh-ins", null, "View progress", progress, Modifier.weight(1f))
                    DailyTile("Sleep", sleep?.value("hours")?.pretty()?.plus(" h") ?: "—", "Goal " +
                        settings.sleepHours.pretty() + " h", sleep?.let { (it.value("hours") / settings.sleepHours).toFloat() },
                        "View wellness", wellness, Modifier.weight(1f), colors.primaryContainer, colors.onPrimaryContainer)
                }
            }
            DashboardCard.HABITS -> Panel(Modifier.fillMaxWidth()) {
                Section("Habits", "View habits", wellness)
                val active = entries.filter { it.kind == Kind.HABIT && it.date <= date }.map { it.id }.toSet()
                val done = day.filter { it.kind == Kind.DONE && it.group in active }.map { it.group }.distinct().size
                if (active.isEmpty()) Empty("Add a habit to see your daily progress.")
                else {
                    Text(done.toString() + " of " + active.size + " complete")
                    SlimBar(done.toFloat() / active.size)
                }
            }
            DashboardCard.CHALLENGE -> ChallengePanel(settings, date, entries, wellness)
        }
    }
    if (order.all { it in settings.hiddenDashboardCards }) Empty("Choose the cards you want in Daily summary.")
    if (customizing) DashboardPreferences(settings, { customizing = false }) { reordered, hidden ->
        model.updatePreferences { it.copy(dashboardOrder = reordered, hiddenDashboardCards = hidden) }
        customizing = false
    }
}

@Composable
private fun DailyTile(
    title: String, value: String, detail: String, fraction: Float?, actionLabel: String, action: () -> Unit,
    modifier: Modifier, color: Color = MaterialTheme.colorScheme.surface,
    foreground: Color = MaterialTheme.colorScheme.onSurface,
) {
    Panel(modifier, color, foreground) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(value, style = MaterialTheme.typography.titleLarge)
        Text(detail, style = MaterialTheme.typography.bodySmall)
        if (fraction != null) SlimBar(fraction)
        TextButton(onClick = action, contentPadding = PaddingValues(0.dp)) { Text(actionLabel) }
    }
}

@Composable
private fun DashboardPreferences(
    settings: Settings, dismiss: () -> Unit, save: (List<DashboardCard>, Set<DashboardCard>) -> Unit,
) {
    var order by remember { mutableStateOf(settings.dashboardOrder) }
    var hidden by remember { mutableStateOf(settings.hiddenDashboardCards) }
    AlertDialog(onDismissRequest = dismiss, title = { Text("Customize Today") },
        text = {
            Column {
                order.forEachIndexed { index, card ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(card !in hidden, onCheckedChange = { visible ->
                            hidden = if (visible) hidden - card else hidden + card
                        })
                        Text(card.title, Modifier.weight(1f))
                        TextButton(enabled = index > 0, onClick = {
                            order = order.toMutableList().apply { add(index - 1, removeAt(index)) }
                        }, contentPadding = PaddingValues(6.dp)) { Text("Up") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { save(order, hidden) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } })
}
