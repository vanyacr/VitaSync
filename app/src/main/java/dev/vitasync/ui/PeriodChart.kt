package dev.vitasync.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.vitasync.domain.Entry
import dev.vitasync.domain.Kind
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
internal fun PeriodChart(
    title: String, entries: List<Entry>, end: LocalDate, kind: Kind, field: String, unit: String,
    selectableRange: Boolean = true,
) {
    var days by rememberSaveable { mutableIntStateOf(7) }
    var selection by remember(end, days) { mutableIntStateOf(days - 1) }
    val start = end.minusDays(days.toLong() - 1L)
    val totals = remember(entries, end, days, kind, field) {
        val sums = entries.filter { it.kind == kind && it.date in start..end }
            .groupBy { it.date }.mapValues { (_, items) -> items.sumOf { it.value(field) } }
        List(days) { index -> sums[start.plusDays(index.toLong())] ?: 0.0 }
    }
    val active = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    Panel(Modifier.fillMaxWidth()) {
        Section(title)
        if (selectableRange) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(7, 30).forEach { span ->
                FilterChip(days == span, onClick = { days = span }, label = { Text(span.toString() + " days") })
            }
        }
        if (totals.all { it <= 0 }) Empty("Your entries will appear here as you log them.")
        else {
            val maximum = totals.max()
            Text(start.plusDays(selection.toLong()).displayDate() + " · " + totals[selection].pretty() + " " + unit)
            Canvas(Modifier.fillMaxWidth().height(108.dp)) {
                val step = size.width / days
                val width = step * .68f
                for ((index, amount) in totals.withIndex()) {
                    val left = index * step + (step - width) / 2
                    val height = (size.height * (amount / maximum)).toFloat().coerceAtLeast(2.dp.toPx())
                    drawRoundRect(if (index == selection) active else if (amount > 0) active.copy(alpha = .38f) else track,
                        topLeft = Offset(left, size.height - height), size = Size(width, height),
                        cornerRadius = CornerRadius(2.dp.toPx()))
                }
            }
            Slider(selection.toFloat(), onValueChange = { selection = it.roundToInt() },
                valueRange = 0f..(days - 1).toFloat(), steps = days - 2,
                modifier = Modifier.semantics { contentDescription = "Select a day in " + title.lowercase() })
        }
    }
}
