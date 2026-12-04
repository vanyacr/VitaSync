package dev.vitasync.widgets

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dev.vitasync.MainActivity
import dev.vitasync.domain.DaySummary
import dev.vitasync.domain.Entry
import dev.vitasync.domain.Kind
import dev.vitasync.domain.Settings
import dev.vitasync.domain.weightTrend
import dev.vitasync.domain.widgetWaterAllowed
import dev.vitasync.repository
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlin.math.roundToInt

private data class WidgetPalette(val background: Color, val text: Color, val highlight: Color, val track: Color)
private val lightPalette = WidgetPalette(Color(0xFFE1EDD4), Color(0xFF173B29), Color(0xFF315F43), Color(0xFF9EB99E))
private val darkPalette = WidgetPalette(Color(0xFF183829), Color(0xFFFFFCF4), Color(0xFFDCEBC8), Color(0xFF577565))
private val WidgetColors = compositionLocalOf { lightPalette }

class OverviewReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = OverviewWidget() }
class HydrationReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = HydrationWidget() }
class WeightReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = WeightWidget() }

class ProteinReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = ProteinWidget() }
class HabitsReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = HabitsWidget() }

suspend fun refreshWidgets(context: Context) {
    OverviewWidget().updateAll(context)
    HydrationWidget().updateAll(context)
    WeightWidget().updateAll(context)
    ProteinWidget().updateAll(context)
    HabitsWidget().updateAll(context)
}

private fun tap(context: Context, page: String): Action = actionStartActivity(
    Intent(context, MainActivity::class.java)
        .setAction(Intent.ACTION_VIEW)
        .setData(android.net.Uri.parse("vitasync://widget/" + page.lowercase(Locale.ROOT)))
        .putExtra("destination", page)
)

class AddWidgetWater : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        context.repository().addWidgetWater()
        refreshWidgets(context)
    }
}

private val habitKey = ActionParameters.Key<String>("habit-id")
class CompleteWidgetHabit : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        parameters[habitKey]?.let { context.repository().completeWidgetHabit(it) }
        refreshWidgets(context)
    }
}

class ProteinWidget : VitaWidget("Nutrition")
class HabitsWidget : VitaWidget("Wellness")
class OverviewWidget : VitaWidget("Today")
class HydrationWidget : VitaWidget("Hydration")
class WeightWidget : VitaWidget("Progress")

abstract class VitaWidget(private val page: String) : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override val stateDefinition = null

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repository = context.repository()
        val settingsFlow = repository.settings.catch { emit(Settings()) }
        val entriesFlow = repository.entries.catch { emit(emptyList()) }
        provideContent {
            val settings by settingsFlow.collectAsState(Settings())
            val hidden = settings.privateWidgets || settings.biometric || !settings.onboarded
            val today by produceState(LocalDate.now()) {
                while (true) {
                    delay(15_000)
                    value = LocalDate.now()
                }
            }
            val entries = if (hidden) emptyList() else entriesFlow.collectAsState(emptyList()).value
            val summary = DaySummary(entries.filter { it.date == today })

            val systemDark = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
                Configuration.UI_MODE_NIGHT_YES
            val palette = if (settings.theme == "Dark" || (settings.theme == "System" && systemDark)) darkPalette else lightPalette
            CompositionLocalProvider(WidgetColors provides palette) {
            Column(GlanceModifier.fillMaxSize().cornerRadius(20.dp).background(palette.background).padding(12.dp)) {
                Label(when (page) { "Today" -> "VITASYNC TODAY"; "Hydration" -> "HYDRATION"; "Nutrition" -> "PROTEIN"; "Wellness" -> "HABITS"; else -> "WEIGHT PROGRESS" }, 11, palette.highlight)
                Spacer(GlanceModifier.height(4.dp))
                if (hidden) {
                    Text("Open VitaSync", GlanceModifier.clickable(tap(context, page)),
                        style = TextStyle(color = ColorProvider(palette.text), fontSize = 16.sp))
                } else when (page) {
                    "Today" -> {
                        Row(GlanceModifier.fillMaxWidth()) {
                            Metric("Calories", summary.nutrient("kcal").roundToInt(), settings.kcal, tap(context, "Nutrition"), GlanceModifier.defaultWeight())
                            Metric("Protein · g", summary.nutrient("protein").roundToInt(), settings.protein, tap(context, "Nutrition"), GlanceModifier.defaultWeight())
                        }
                        Row(GlanceModifier.fillMaxWidth()) {
                            Metric("Water · ml", summary.water, settings.water, tap(context, "Hydration"), GlanceModifier.defaultWeight())
                            Metric("Steps", summary.steps, settings.steps, tap(context, "Activity"), GlanceModifier.defaultWeight())
                        }
                    }
                    "Hydration" -> Metric("ml today", summary.water, settings.water, tap(context, page))
                    "Nutrition" -> {
                        val protein = summary.nutrient("protein").roundToInt()
                        Metric("Protein Â· g", protein, settings.protein, tap(context, page))
                        Label((settings.protein - protein).coerceAtLeast(0).toString() + " g remaining", 12)
                        WidgetLink("Open food diary", tap(context, page))
                    }
                    "Wellness" -> {
                        val habits = entries.filter { it.kind == Kind.HABIT && it.id in settings.widgetHabits && it.date <= today }
                        val done = entries.filter { it.kind == Kind.DONE && it.date == today }.map { it.group }.toSet()
                        if (habits.isEmpty()) WidgetLink("Choose habits in VitaSync", tap(context, page))
                        else {
                            Label(habits.count { it.id in done }.toString() + "/" + habits.size + " complete", 12)
                            val visible = if (LocalSize.current.height >= 152.dp) 3 else 1
                            habits.take(visible).forEach { habit ->
                                if (habit.id in done) Label("âœ“ " + habit.name, 13)
                                else WidgetLink(habit.name, actionRunCallback<CompleteWidgetHabit>(actionParametersOf(habitKey to habit.id)))
                            }
                        }
                    }
                    else -> WeightContent(context, entries, settings, today)
                }
                if (page == "Hydration" && settings.widgetWaterAllowed()) {
                    Text("+" + settings.widgetWaterMl + " ml", GlanceModifier.clickable(actionRunCallback<AddWidgetWater>()).padding(top = 6.dp),
                        style = TextStyle(color = ColorProvider(palette.highlight), fontSize = 15.sp, fontWeight = FontWeight.Bold))
                }
            }
            }
        }
    }
}

@Composable
private fun WidgetLink(text: String, action: Action) {
    Text(text, GlanceModifier.fillMaxWidth().clickable(action).padding(top = 4.dp),
        style = TextStyle(color = ColorProvider(WidgetColors.current.highlight), fontSize = 13.sp,
            fontWeight = FontWeight.Bold), maxLines = 1)
}

@Composable
private fun Label(text: String, size: Int, color: Color = WidgetColors.current.text) {
    Text(text, style = TextStyle(color = ColorProvider(color), fontSize = size.sp), maxLines = 1)
}

@Composable
private fun Metric(label: String, value: Int, target: Int, action: Action, modifier: GlanceModifier = GlanceModifier) {
    Column(modifier.clickable(action).padding(end = 6.dp)) {
        Label(label + "  " + value + "/" + target, 11)
        LinearProgressIndicator((value.toFloat() / target).coerceIn(0f, 1f),
            modifier = GlanceModifier.fillMaxWidth().height(3.dp),
            color = ColorProvider(WidgetColors.current.highlight), backgroundColor = ColorProvider(WidgetColors.current.track))
        Spacer(GlanceModifier.height(4.dp))
    }
}

@Composable
private fun WeightContent(context: Context, entries: List<Entry>, settings: Settings, today: LocalDate) {
    val latest = entries.firstOrNull { it.kind == Kind.WEIGHT && it.date <= today }
    val start = settings.startingWeight ?: entries.lastOrNull { it.kind == Kind.WEIGHT && it.date <= today }?.value("kg")
    Column(GlanceModifier.fillMaxWidth().clickable(tap(context, "Progress"))) {
        if (latest == null) Label("Log your first weight", 13)
        else {
            Label(String.format(Locale.getDefault(), "%.1f kg", latest.value("kg")), 19)
            if (start != null) Label(String.format(Locale.getDefault(), "%+.1f kg from start", latest.value("kg") - start), 11)
            val points = weightTrend(entries, today, 7)
            if (points.size > 1 && LocalSize.current.height >= 118.dp) {
                Label(String.format(Locale.getDefault(), "%+.1f kg over logged week", points.last().value - points.first().value), 11)
            }
            if (points.size > 1 && LocalSize.current.height >= 100.dp) {
                val min = points.minOf { it.value }
                val range = (points.maxOf { it.value } - min).coerceAtLeast(0.25)
                val blocks = "▁▂▃▄▅▆▇█"
                Label(points.map { blocks[((it.value - min) / range * 7).roundToInt().coerceIn(0, 7)] }.joinToString(""), 14, WidgetColors.current.highlight)
            }
        }
    }
}
