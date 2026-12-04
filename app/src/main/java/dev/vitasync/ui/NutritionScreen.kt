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
import kotlin.math.abs

private data class LibraryFood(val key: String, val food: Food, val custom: Entry? = null)

@Composable
fun NutritionScreen(settings: Settings, date: LocalDate, entries: List<Entry>, model: WellnessViewModel,
    add: (Kind, String) -> Unit, edit: (Entry) -> Unit) {
    val day = entries.filter { it.date == date && it.kind == Kind.FOOD }
    val totals = DaySummary(day)
    val targets = listOf(settings.kcal, settings.protein, settings.carbs, settings.fat, settings.fibre)
    var search by rememberSaveable { mutableStateOf("") }
    var library by rememberSaveable { mutableStateOf("Recent") }
    var destination by rememberSaveable { mutableStateOf(meals.first()) }
    var portion by remember { mutableStateOf<Food?>(null) }
    var copyGroup by remember { mutableStateOf<String?>(null) }
    var saveGroup by remember { mutableStateOf<String?>(null) }
    var selectedMeal by remember { mutableStateOf<Entry?>(null) }
    var deleteMeal by remember { mutableStateOf<Entry?>(null) }
    var recipeEditor by remember { mutableStateOf(false) }
    var recipeToEdit by remember { mutableStateOf<Entry?>(null) }
    val catalog = remember(entries) {
        starterFoods.map { LibraryFood("starter:" + it.name, it) } +
            entries.filter { it.kind == Kind.CUSTOM_FOOD && it.value("grams") > 0 }.map {
                LibraryFood(it.id, it.asFood(), it)
            }
    }
    val recent = remember(entries, catalog) {
        entries.filter { it.kind == Kind.FOOD && it.value("grams") > 0 }.distinctBy { it.name }.take(10)
            .map { entry -> LibraryFood(catalog.firstOrNull { it.food.name == entry.name }?.key ?: "recent:" + entry.name, entry.asFood()) }
    }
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
                Text(total.pretty() + unit + " · " + abs(remaining).pretty() + unit +
                    if (remaining >= 0) " left" else " above target")
            }
            SlimBar((total / target).toFloat())
        }
    }
    Panel(Modifier.fillMaxWidth()) {
        Section("Food library", "Custom food") { add(Kind.CUSTOM_FOOD, "") }
        OutlinedTextField(value = search, onValueChange = { search = it.take(100); library = "All" },
            label = { Text("Search foods") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Recent", "Favourites", "All").forEach { filter ->
                FilterChip(selected = library == filter, onClick = { library = filter; search = "" }, label = { Text(filter) })
            }
        }
        Picker("Log to", destination, meals) { destination = it }
        Empty("Starter foods and household portions are estimates.")
        val results = when (library) {
            "Recent" -> recent
            "Favourites" -> (catalog + recent).distinctBy { it.key }.filter { it.key in settings.favoriteFoods }
            else -> catalog.filter {
                it.food.name.contains(search.trim(), ignoreCase = true) ||
                    (it.food.name == "Roti" && "chapati".contains(search.trim(), ignoreCase = true))
            }
        }
        if (results.isEmpty()) Empty(when (library) {
            "Recent" -> "Logged foods will appear here. Open All to browse the library."
            "Favourites" -> "Save foods you use often from the library."
            else -> "No matching foods. Try another name or create a custom food."
        })
        results.forEach { item ->
            Row(Modifier.fillMaxWidth()) {
                TextButton(onClick = { portion = item.food }, modifier = Modifier.weight(1f)) { Text(item.food.name) }
                TextButton(onClick = {
                    model.updatePreferences { current ->
                        val names = current.favoriteFoods
                        current.copy(favoriteFoods = if (item.key in names) names - item.key else names + item.key)
                    }
                }) { Text(if (item.key in settings.favoriteFoods) "Unsave" else "Favourite") }
                item.custom?.let { entry -> TextButton(onClick = { edit(entry) }) { Text("Edit") } }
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
            if (entries.any { it.kind == Kind.FOOD && it.group == group && it.date < date }) {
                TextButton(onClick = { copyGroup = group }) { Text("Copy from an earlier date") }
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
    Panel(Modifier.fillMaxWidth()) {
        Section("Recipes", "Create recipe") { recipeToEdit = null; recipeEditor = true }
        val recipes = entries.filter { it.kind == Kind.RECIPE }
        if (recipes.isEmpty()) Empty("Build a recipe from weighed ingredients and reuse it by serving.")
        recipes.forEach { recipe ->
            val serving = recipeFood(recipe.name, recipe.children, recipe.value("servings").toInt())
            Row(Modifier.fillMaxWidth()) {
                TextButton(onClick = { portion = serving }, modifier = Modifier.weight(1f)) { Text(recipe.name) }
                TextButton(onClick = { recipeToEdit = recipe; recipeEditor = true }) { Text("Edit") }
            }
        }
    }
    if (recipeEditor) RecipeDialog(date, catalog.map { it.food }, recipeToEdit, dismiss = { recipeEditor = false },
        save = { model.saveRecipe(it); recipeEditor = false },
        delete = { model.delete(it); recipeEditor = false })
    PeriodChart("Weekly calories", entries, date, Kind.FOOD, "kcal", "kcal", selectableRange = false)
    portion?.let { food -> PortionDialog(food, destination, { portion = null }) { grams, meal ->
        model.save(Entry(Kind.FOOD, date, food.name, food.portion(grams), note = "Estimated values", group = meal))
        portion = null
    } }
    copyGroup?.let { group ->
        val days = entries.filter { it.kind == Kind.FOOD && it.group == group && it.date < date }.groupBy { it.date }
        val dates = days.keys.sortedDescending().map(LocalDate::toString)
        if (dates.isNotEmpty()) {
            var source by remember(group) { mutableStateOf(dates.first()) }
            AlertDialog(onDismissRequest = { copyGroup = null }, title = { Text("Copy " + group.lowercase()) },
                text = { Picker("Earlier date", source, dates) { source = it } },
                confirmButton = { TextButton(onClick = {
                    days[LocalDate.parse(source)]?.let { model.copyMeal(it, date, group) }
                    copyGroup = null
                }) { Text("Copy foods") } },
                dismissButton = { TextButton(onClick = { copyGroup = null }) { Text("Cancel") } })
        }
    }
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
        var group by remember(savedMeal.id) { mutableStateOf(destination) }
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

private fun Entry.asFood() = Food(name, value("grams"), values.filterKeys { it in nutrients })

@Composable
private fun PortionDialog(food: Food, initialMeal: String, dismiss: () -> Unit, save: (Double, String) -> Unit) {
    var text by remember { mutableStateOf(if (food.recipePortion) "1" else food.grams.pretty()) }
    var meal by remember { mutableStateOf(initialMeal) }
    var unit by remember { mutableStateOf(if (food.recipePortion) "serving" else "g") }
    val portion = parseNumber(text)?.let { food.servingGrams(it, unit) }
    AlertDialog(onDismissRequest = dismiss, title = { Text(food.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = text, onValueChange = { text = it.take(12) }, label = { Text("Quantity") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                if (food.servingUnits.size > 1) Picker("Unit", unit, food.servingUnits.keys.toList()) {
                    unit = it
                    text = if (it == "g") food.grams.pretty() else "1"
                }
                Picker("Meal", meal, meals) { meal = it }
                portion?.let { Text("Estimated " + food.portion(it).getValue("kcal").pretty() + " kcal") }
            }
        },
        confirmButton = { TextButton(enabled = portion != null, onClick = { portion?.let { save(it, meal) } }) { Text("Log food") } },
        dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } })
}
