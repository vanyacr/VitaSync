package dev.vitasync.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vitasync.domain.Entry
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val light = lightColorScheme(
    primary = Color(0xFF245740), onPrimary = Color.White, primaryContainer = Color(0xFFDDEACA),
    onPrimaryContainer = Color(0xFF163825), secondaryContainer = Color(0xFFE7E2F3),
    onSecondaryContainer = Color(0xFF352950), background = Color(0xFFF7F5ED), onBackground = Color(0xFF1B2820),
    surface = Color(0xFFFFFCF5), onSurface = Color(0xFF1B2820), surfaceVariant = Color(0xFFE8E9DF),
    onSurfaceVariant = Color(0xFF4D5951), outline = Color(0xFF748177),
)
private val dark = darkColorScheme(
    primary = Color(0xFFBCE2B9), onPrimary = Color(0xFF153724), primaryContainer = Color(0xFF294736),
    onPrimaryContainer = Color(0xFFE2F4D6), secondaryContainer = Color(0xFF433951),
    onSecondaryContainer = Color(0xFFECE0FB), background = Color(0xFF111A15), onBackground = Color(0xFFF0F2E9),
    surface = Color(0xFF1C2820), onSurface = Color(0xFFF0F2E9), surfaceVariant = Color(0xFF303D32),
    onSurfaceVariant = Color(0xFFC3D0C0), outline = Color(0xFF96A697),
)
private val typography = Typography(
    headlineLarge = TextStyle(fontFamily = FontFamily.Serif, fontSize = 36.sp, lineHeight = 40.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.Serif, fontSize = 29.sp, lineHeight = 34.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 21.sp),
)

@Composable
fun VitaTheme(theme: String, content: @Composable () -> Unit) {
    val useDark = theme == "Dark" || theme == "System" && isSystemInDarkTheme()
    MaterialTheme(colorScheme = if (useDark) dark else light, typography = typography, content = content)
}

fun LocalDate.displayDate(): String = format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault()))
fun Double.pretty(): String = if (this == roundToInt().toDouble()) roundToInt().toString()
    else String.format(Locale.getDefault(), "%.1f", this)

@Composable
fun Panel(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surface,
    foreground: Color = MaterialTheme.colorScheme.onSurface,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(modifier, shape = RoundedCornerShape(24.dp), color = color, contentColor = foreground, tonalElevation = 1.dp) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
fun Section(title: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        if (action != null) TextButton(onClick = onAction) { Text(action) }
    }
}

@Composable
fun Empty(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
fun Ring(progress: Float, label: String, modifier: Modifier = Modifier) {
    val target = progress.coerceIn(0f, 1f)
    val arc by animateFloatAsState(target, tween(650), label = "goal")
    val tint = LocalContentColor.current
    Box(modifier.size(88.dp).semantics { progressBarRangeInfo = ProgressBarRangeInfo(target, 0f..1f) },
        contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(4.dp)) {
            val stroke = Stroke(6.dp.toPx(), cap = StrokeCap.Round)
            val inset = stroke.width / 2
            val bounds = Size(size.width - inset * 2, size.height - inset * 2)
            drawArc(tint.copy(alpha = 0.20f), -90f, 360f, false, Offset(inset, inset), bounds, style = stroke)
            drawArc(tint, -90f, arc * 360f, false, Offset(inset, inset), bounds, style = stroke)
        }
        Text(label, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun EntryRow(entry: Entry, detail: String, onEdit: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onEdit),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(entry.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail.isNotBlank()) Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Text("Edit", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
fun Picker(label: String, value: String, choices: List<String>, onChoose: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }) { Text(label + " · " + value) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            choices.forEach { choice ->
                DropdownMenuItem(text = { Text(choice) }, onClick = { open = false; onChoose(choice) })
            }
        }
    }
}

@Composable
fun SlimBar(progress: Float, modifier: Modifier = Modifier) {
    val target = progress.coerceIn(0f, 1f)
    val fill by animateFloatAsState(target, label = "progress")
    val shape = RoundedCornerShape(10.dp)
    val tint = LocalContentColor.current
    Box(modifier.fillMaxWidth().height(5.dp).background(tint.copy(alpha = 0.16f), shape)
        .semantics { progressBarRangeInfo = ProgressBarRangeInfo(target, 0f..1f) }) {
        Box(Modifier.fillMaxWidth(fill).height(5.dp).background(tint, shape))
    }
}
