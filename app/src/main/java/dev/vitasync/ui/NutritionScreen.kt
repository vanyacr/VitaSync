package dev.vitasync.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.vitasync.WellnessViewModel
import dev.vitasync.domain.*
import java.time.LocalDate

@Composable
fun NutritionScreen(settings: Settings, date: LocalDate, entries: List<Entry>, model: WellnessViewModel,
    add: (Kind, String) -> Unit, edit: (Entry) -> Unit) {
    val day = entries.filter { it.date == date && it.kind == Kind.FOOD }
    val totals = DaySummary(day)
    val targets = listOf(settings.kcal, settings.protein, settings.carbs, settings.fat, settings.fibre)
    var search by rememberSaveable { mutableStateOf("") }
    var browsing by rememberSaveable { mutableStateOf(false) }
    var portion by remember { mutableStateOf<Food?>(null) }
    var saveGroup by remember { mutableStateOf<String?>(null) }
    var selectedMeal by remember { mutableStateOf<Entry?>(null) }
    var deleteMeal by remember { mutableStateOf<Entry?>(null) }
    val custom = entries.filter { it.kind == Kind.CUSTOM_FOOD }
    val saved = entries.filter { it.kind == Kind.SAVED_MEAL }
    Panel(Modifier.fillMaxWidth(), MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer) {
        Section("Daily nutrition")
        nutrients.entries.forEachIndexed { index, (key, label) ->
            val total = totals.nutrient(key)
            val target = targets[index]
            val remaining = target - total
            val unit = if (key == "kcal") " kcal" else " g"
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label)
                Text(total.pretty() + unit + " · " + kotlin.math.abs(remaining).pretty() + unit +
                    if (remaining >= 0) " left" else " over")
            }
            SlimBar((total / target).toFloat())
        }
    }
    Panel(Modifier.fillMaxWidth()) {
        Section("Food library", "Custom food") { add(Kind.CUSTOM_FOOD, "") }
        OutlinedTextField(value = search, onValueChange = { search = it.take(100); browsing = true },
            label = { Text("Search Indian foods") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Empty("Starter values are estimates per 100 g. Recipes and portions vary.")
        if (!browsing) TextButton(onClick = { browsing = true }) { Text("Browse starter foods") }
        else {
            val matches = starterFoods.filter { it.name.contains(search.trim(), ignoreCase = true) }
            val customMatches = custom.filter { it.name.contains(search.trim(), ignoreCase = true) }
            if (matches.isEmpty() && customMatches.isEmpty()) Empty("No matching foods. Try another name or create a custom food.")
            matches.forEach { food ->
                TextButton(onClick = { portion = food }) { Text(food.name + " · " + food.nutrients.getValue("kcal").pretty() + " kcal") }
            }
            customMatches.forEach { entry ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { portion = Food(entry.name, entry.value("grams"), entry.values.filterKeys { it in nutrients }) },
                        modifier = Modifier.weight(1f)) { Text(entry.name) }
                    TextButton(onClick = { edit(entry) }) { Text("Edit") }
                }
            }
        }
    }
    meals.forEach { group ->
        val meal = day.filter { it.group == group }
        Panel(Modifier.fillMaxWidth()) {
            Section(group, "Add manually") { add(Kind.FOOD, group) }
            if (meal.isEmpty()) Empty("No foods logged.")
            meal.forEach { item ->
                EntryRow(item, item.value("grams").pretty() + " g · " + item.value("kcal").pretty() + " kcal estimated") { edit(item) }
            }
            if (meal.isNotEmpty()) TextButton(onClick = { saveGroup = group }) { Text("Save this meal") }
        }
    }
    Panel(Modifier.fillMaxWidth()) {
        Section("Saved meals")
        if (saved.isEmpty()) Empty("Save a logged meal to reuse all its foods and portions.")
        saved.forEach { meal ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = { selectedMeal = meal }, modifier = Modifier.weight(1f)) {
                    Text(meal.name + " · " + meal.children.size + " foods")
                }
                TextButton(onClick = { deleteMeal = meal }) { Text("Delete") }
            }
        }
    }
    portion?.let { food -> PortionDialog(food, { portion = null }) { grams, meal ->
        model.save(Entry(Kind.FOOD, date, food.name, food.portion(grams), note = "Estimated values", group = meal))
        portion = null
    } }
    saveGroup?.let { group ->
        var title by remember(group) { mutableStateOf(group) }
        AlertDialog(onDismissRequest = { saveGroup = null }, title = { Text("Save meal") },
            text = { OutlinedTextField(value = title, onValueChange = { title = it.take(100) }, label = { Text("Meal name") }, singleLine = true) },
            confirmButton = { TextButton(enabled = title.isNotBlank(), onClick = {
                model.saveMeal(title.trim(), day.filter { it.group == group }, date)
                saveGroup = null
            }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { saveGroup = null }) { Text("Cancel") } })
    }
    selectedMeal?.let { savedMeal ->
        var group by remember(savedMeal.id) { mutableStateOf(meals.first()) }
        AlertDialog(onDismissRequest = { selectedMeal = null }, title = { Text(savedMeal.name) },
            text = { Picker("Add to", group, meals) { group = it } },
            confirmButton = { TextButton(onClick = { model.useMeal(savedMeal, date, group); selectedMeal = null }) { Text("Add meal") } },
            dismissButton = { TextButton(onClick = { selectedMeal = null }) { Text("Cancel") } })
    }
    deleteMeal?.let { meal ->
        AlertDialog(onDismissRequest = { deleteMeal = null }, title = { Text("Delete saved meal?") },
            confirmButton = { TextButton(onClick = { model.delete(meal); deleteMeal = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleteMeal = null }) { Text("Cancel") } })
    }
}

@Composable
private fun PortionDialog(food: Food, dismiss: () -> Unit, save: (Double, String) -> Unit) {
    var text by remember { mutableStateOf(food.grams.pretty()) }
    var meal by remember { mutableStateOf(meals.first()) }
    val portion = parseNumber(text)?.takeIf { it in 0.1..5000.0 }
    AlertDialog(onDismissRequest = dismiss, title = { Text(food.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = text, onValueChange = { text = it.take(12) }, label = { Text("Serving (g)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                Picker("Meal", meal, meals) { meal = it }
                portion?.let { Text("Estimated " + food.portion(it).getValue("kcal").pretty() + " kcal") }
            }
        },
        confirmButton = { TextButton(enabled = portion != null, onClick = { portion?.let { save(it, meal) } }) { Text("Log food") } },
        dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } })
}
