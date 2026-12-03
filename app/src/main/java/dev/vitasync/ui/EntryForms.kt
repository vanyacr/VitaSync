package dev.vitasync.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.vitasync.domain.Entry
import dev.vitasync.domain.Kind
import dev.vitasync.domain.meals
import dev.vitasync.domain.nutrients
import java.time.LocalDate

data class EntryEditor(val kind: Kind, val date: LocalDate, val group: String, val entry: Entry? = null)

private data class Field(val key: String, val label: String, val min: Double, val max: Double, val whole: Boolean = false)

private fun fields(kind: Kind): List<Field> = when (kind) {
    Kind.FOOD, Kind.CUSTOM_FOOD -> listOf(Field("grams", "Serving (g)", 0.1, 5000.0)) +
        nutrients.map { (key, label) -> Field(key, label + if (key == "kcal") " (kcal)" else " (g)", 0.0, 15000.0) }
    Kind.WATER -> listOf(Field("ml", "Water (ml)", 1.0, 10000.0, true))
    Kind.STEPS -> listOf(Field("steps", "Steps", 1.0, 150000.0, true))
    Kind.EXERCISE -> listOf(Field("minutes", "Duration (min)", 1.0, 1440.0, true))
    Kind.WEIGHT -> listOf(Field("kg", "Weight (kg)", 1.0, 700.0))
    Kind.MEASUREMENT -> listOf(Field("cm", "Measurement (cm)", 1.0, 500.0))
    Kind.SLEEP -> listOf(Field("hours", "Sleep (hours)", 0.1, 24.0), Field("quality", "Quality (1–5)", 1.0, 5.0, true))
    Kind.CHECK_IN -> listOf("Mood", "Energy", "Hunger").map { Field(it.lowercase(), it + " (1–5)", 1.0, 5.0, true) }
    else -> emptyList()
}

fun Double.editable(): String = toBigDecimal().stripTrailingZeros().toPlainString()

fun parseNumber(input: String): Double? = input.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

@Composable
fun EntryDialog(config: EntryEditor, today: LocalDate, onDismiss: () -> Unit, onSave: (Entry) -> Unit, onDelete: (Entry) -> Unit) {
    val (kind, initialDate, initialGroup, entry) = config
    val fields = remember(kind) { fields(kind) }
    val named = kind in setOf(Kind.FOOD, Kind.CUSTOM_FOOD, Kind.EXERCISE, Kind.MEASUREMENT, Kind.HABIT, Kind.JOURNAL, Kind.SAVED_MEAL)
    val template = kind in setOf(Kind.CUSTOM_FOOD, Kind.SAVED_MEAL)
    var date by remember { mutableStateOf(initialDate) }
    var datePicker by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf(entry?.name ?: if (kind == Kind.EXERCISE && initialGroup != "Workout") initialGroup else "") }
    var group by remember {
        mutableStateOf(initialGroup.ifBlank {
            when (kind) {
                Kind.FOOD -> meals.first()
                Kind.EXERCISE -> "Workout"
                Kind.CYCLE -> "Period"
                else -> ""
            }
        })
    }
    var note by remember { mutableStateOf(entry?.note.orEmpty()) }
    var showErrors by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val numbers = remember {
        mutableStateMapOf<String, String>().apply {
            fields.forEach { field -> this[field.key] = entry?.values?.get(field.key)?.editable().orEmpty() }
        }
    }
    val parsed = fields.associateWith { parseNumber(numbers[it.key].orEmpty()) }
    val invalid = parsed.filter { (field, value) ->
        value == null || value !in field.min..field.max || field.whole && value % 1 != 0.0
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text((if (entry == null) "Log " else "Edit ") + kind.title.lowercase()) },
        text = {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!template) OutlinedButton(onClick = { datePicker = true }) { Text(date.displayDate()) }
                if (named) OutlinedTextField(value = name, onValueChange = { name = it.take(100) },
                    label = { Text(if (kind == Kind.JOURNAL) "Title" else "Name") }, singleLine = true,
                    isError = showErrors && name.isBlank(), modifier = Modifier.fillMaxWidth())
                when (kind) {
                    Kind.FOOD -> Picker("Meal", group, meals) { group = it }
                    Kind.CYCLE -> Picker("Cycle", group, listOf("Period", "Spotting", "Symptom", "Other")) { group = it }
                    Kind.EXERCISE -> Picker("Session", group, listOf("Workout", "Morning walk", "Evening walk", "Other")) { group = it }
                    else -> Unit
                }
                fields.forEach { field ->
                    val error = showErrors && field in invalid
                    OutlinedTextField(value = numbers[field.key].orEmpty(),
                        onValueChange = { numbers[field.key] = it.take(12) }, label = { Text(field.label) },
                        isError = error, modifier = Modifier.fillMaxWidth(), singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = if (field.whole) KeyboardType.Number else KeyboardType.Decimal),
                        supportingText = if (error) ({ Text("Enter " + field.min.pretty() + " to " + field.max.pretty()) }) else null)
                }
                if (kind in setOf(Kind.FOOD, Kind.CUSTOM_FOOD)) Empty("Treat nutrition values as estimates.")
                if (!template) OutlinedTextField(value = note, onValueChange = { note = it.take(4000) }, modifier = Modifier.fillMaxWidth(),
                    label = { Text(when (kind) { Kind.CHECK_IN -> "Cravings or notes"; Kind.JOURNAL -> "Journal entry"; else -> "Notes (optional)" }) },
                    minLines = if (kind == Kind.JOURNAL) 3 else 1,
                    isError = showErrors && kind == Kind.JOURNAL && note.isBlank())
                if (entry != null) TextButton(onClick = { deleting = true }) { Text("Delete entry", color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                showErrors = true
                if (invalid.isEmpty() && (!named || name.isNotBlank()) && (kind != Kind.JOURNAL || note.isNotBlank())) {
                    val original = entry ?: Entry(kind, date, name)
                    onSave(original.copy(date = date, name = if (named) name.trim() else kind.title,
                        group = group, note = note.trim(), values = parsed.mapKeys { it.key.key }.mapValues { checkNotNull(it.value) }))
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
    if (datePicker) DateDialog(date, today, { datePicker = false }) { date = it; datePicker = false }
    if (deleting && entry != null) AlertDialog(
        onDismissRequest = { deleting = false }, title = { Text("Delete " + entry.name + "?") },
        text = if (kind == Kind.HABIT) ({ Text("Its completion history will also be deleted.") }) else null,
        confirmButton = { TextButton(onClick = { onDelete(entry) }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancel") } },
    )
}
