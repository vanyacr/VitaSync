package dev.vitasync.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.vitasync.domain.Entry
import dev.vitasync.domain.Food
import dev.vitasync.domain.Kind
import dev.vitasync.domain.recipeFood
import java.time.LocalDate

@Composable
internal fun RecipeDialog(date: LocalDate, foods: List<Food>, original: Entry?, dismiss: () -> Unit,
    save: (Entry) -> Unit, delete: (Entry) -> Unit) {
    var name by remember { mutableStateOf(original?.name.orEmpty()) }
    var servingsText by remember { mutableStateOf(original?.value("servings")?.toInt()?.toString() ?: "1") }
    var choice by remember { mutableIntStateOf(0) }
    var gramsText by remember { mutableStateOf("100") }
    var confirmDelete by remember { mutableStateOf(false) }
    val items = remember { mutableStateListOf<Entry>().apply { addAll(original?.children.orEmpty()) } }
    val servings = servingsText.toIntOrNull()?.takeIf { it in 1..100 }
    val grams = parseNumber(gramsText)?.takeIf { it in .1..5000.0 }
    val preview = servings?.takeIf { items.isNotEmpty() && items.sumOf { row -> row.value("grams") } / it >= .1 }
        ?.let { recipeFood(name, items, it) }
    val choices = foods.mapIndexed { index, food -> (index + 1).toString() + ". " + food.name }
    AlertDialog(onDismissRequest = dismiss, title = { Text(if (original == null) "Create recipe" else "Edit recipe") },
        text = {
            Column(Modifier.heightIn(max = 430.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it.take(100) }, label = { Text("Recipe name") }, singleLine = true)
                OutlinedTextField(servingsText, { servingsText = it.take(3) }, label = { Text("Servings in batch") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                Picker("Ingredient", foods[choice].name, choices) { choice = choices.indexOf(it) }
                OutlinedTextField(gramsText, { gramsText = it.take(12) }, label = { Text("Ingredient weight (g)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedButton(enabled = grams != null && items.size < 40, onClick = {
                    val food = foods[choice]
                    items.add(Entry(Kind.FOOD, date, food.name, food.portion(checkNotNull(grams))))
                }) { Text("Add ingredient") }
                items.forEach { part ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(part.name + " · " + part.value("grams").pretty() + " g", Modifier.weight(1f))
                        TextButton(onClick = { items.remove(part) }) { Text("Remove") }
                    }
                }
                if (preview != null) Empty("Per serving · " + preview.nutrients.getValue("kcal").pretty() + " kcal estimated")
                if (original != null) TextButton(onClick = { confirmDelete = true }) { Text("Delete recipe") }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && preview != null, onClick = {
                val entry = original ?: Entry(Kind.RECIPE, date, name.trim())
                save(entry.copy(name = name.trim(), values = mapOf("servings" to checkNotNull(servings).toDouble()),
                    children = items.toList()))
            }) { Text("Save recipe") }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } })
    if (original != null && confirmDelete) AlertDialog(onDismissRequest = { confirmDelete = false },
        title = { Text("Delete this recipe?") }, text = { Text("Previously logged portions will stay in your diary.") },
        confirmButton = { TextButton(onClick = { delete(original) }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } })
}
