package dev.vitasync.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.vitasync.WellnessState
import dev.vitasync.WellnessViewModel
import dev.vitasync.domain.Entry
import dev.vitasync.domain.Kind
import java.time.LocalDate

private enum class Page(val label: String) {
    Today("Today"), Nutrition("Nutrition"), Activity("Activity"), Progress("Progress"), Wellness("Wellness"),
    Hydration("Hydration"), Settings("Settings")
}

private val icons = listOf(Icons.Default.Home, Icons.AutoMirrored.Filled.List, Icons.Default.PlayArrow,
    Icons.Default.DateRange, Icons.Default.Favorite)

@Composable
fun VitaRoot(
    model: WellnessViewModel,
    state: WellnessState,
    target: Pair<String, Int>?,
    authorized: Boolean,
    authenticate: (() -> Unit) -> Unit,
    hasBiometrics: () -> Boolean,
    configureWindow: (Boolean, Boolean) -> Unit,
) {
    val settings = state.settings
    val notice by model.notice.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val haptics = LocalHapticFeedback.current
    var pageName by rememberSaveable { mutableStateOf(Page.Today.name) }
    var dayText by rememberSaveable { mutableStateOf<String?>(null) }
    var quickLog by remember { mutableStateOf(false) }
    var editor by remember { mutableStateOf<EntryEditor?>(null) }
    val date = dayText?.let(LocalDate::parse) ?: state.today
    val page = Page.valueOf(pageName)
    val locked = settings?.biometric == true && !authorized
    val dark = settings?.theme == "Dark" || settings?.theme != "Light" && isSystemInDarkTheme()
    SideEffect { configureWindow(settings == null || settings.secureScreen || settings.biometric, dark) }
    BackHandler(enabled = settings?.onboarded == true && !locked && page != Page.Today) { pageName = Page.Today.name }
    LaunchedEffect(target) {
        if (target != null) {
            pageName = target.first
            dayText = null
        }
    }
    LaunchedEffect(locked) { if (locked) { editor = null; quickLog = false } }
    LaunchedEffect(model, haptics) {
        model.logged.collect { haptics.performHapticFeedback(HapticFeedbackType.LongPress) }
    }
    LaunchedEffect(notice) {
        notice?.let {

            snackbar.showSnackbar(it)
            if (model.notice.value == it) model.notice.value = null
        }
    }

    VitaTheme(settings?.theme ?: "System") {
        if (settings == null || locked) {
            Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { inset ->
                Box(Modifier.fillMaxSize().padding(inset).padding(20.dp), contentAlignment = Alignment.Center) {
                    if (state.storageUnavailable) Panel {
                        Text("Wellness data is unavailable", style = MaterialTheme.typography.headlineMedium)
                        Empty("Restart VitaSync to retry. If the device key has been lost, Android app storage can be cleared to start over.")
                    } else if (locked) Panel {
                        Text("VitaSync is locked", style = MaterialTheme.typography.headlineMedium)
                        Button(onClick = { authenticate {} }) { Text("Unlock") }
                    } else CircularProgressIndicator()
                }
            }
            return@VitaTheme
        }

        if (!settings.onboarded) {
            Onboarding(settings, model, snackbar)
            return@VitaTheme
        }

        val add: (Kind, String) -> Unit = { kind, group -> editor = EntryEditor(kind, date, group) }
        val edit: (Entry) -> Unit = { entry -> editor = EntryEditor(entry.kind, entry.date, entry.group, entry) }
        val move: (Page) -> Unit = { next -> pageName = next.name }
        val entries = state.entries
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            floatingActionButton = {
                if (page != Page.Settings) ExtendedFloatingActionButton(
                    text = { Text("Quick log") },
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    onClick = { quickLog = true },
                )
            },
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    Page.entries.take(5).forEachIndexed { index, destination ->
                        NavigationBarItem(selected = page == destination || page == Page.Hydration && destination == Page.Today,
                            onClick = { move(destination) },
                            icon = { Icon(icons[index], contentDescription = null) }, label = { Text(destination.label) })
                    }
                }
            },
        ) { inset ->
            AnimatedContent(page, modifier = Modifier.padding(inset).fillMaxSize(),
                transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "destination") { current ->
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp).padding(bottom = 88.dp, top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("VitaSync", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        IconButton(onClick = { move(if (current == Page.Settings) Page.Today else Page.Settings) }) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings")
                        }
                    }
                    if (current != Page.Today) Text(current.label, style = MaterialTheme.typography.headlineLarge)
                    if (current != Page.Settings) DayNavigation(date, state.today) { dayText = it.takeUnless { value -> value == state.today }?.toString() }
                    when (current) {
                        Page.Today -> TodayScreen(settings, date, entries, model, { move(Page.Hydration) }, { move(Page.Nutrition) },
                            { move(Page.Activity) }, { move(Page.Progress) }, { move(Page.Wellness) }, { add(Kind.WEIGHT, "") })
                        Page.Nutrition -> NutritionScreen(settings, date, entries, model, add, edit)
                        Page.Activity -> ActivityScreen(settings, date, entries, add, edit)
                        Page.Progress -> ProgressScreen(settings, date, entries, add, edit)
                        Page.Wellness -> WellnessScreen(settings, date, entries, model, add, edit)
                        Page.Hydration -> HydrationScreen(settings, date, entries, model, add, edit)
                        Page.Settings -> SettingsScreen(settings, entries.isEmpty(), model, authenticate, hasBiometrics)
                    }
                }
            }
        }

        if (quickLog) AlertDialog(
            onDismissRequest = { quickLog = false },
            title = { Text("Quick log") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    val suggested = when (page) {
                        Page.Nutrition -> Kind.FOOD
                        Page.Activity -> Kind.STEPS
                        Page.Hydration -> Kind.WATER
                        Page.Progress -> Kind.WEIGHT
                        Page.Wellness -> Kind.CHECK_IN
                        else -> Kind.WATER
                    }
                    (listOf(suggested) + listOf(Kind.WATER, Kind.FOOD, Kind.STEPS, Kind.EXERCISE, Kind.WEIGHT,
                        Kind.SLEEP, Kind.CHECK_IN, Kind.JOURNAL)).distinct().forEach { kind ->
                        TextButton(onClick = {
                            quickLog = false
                            if (kind == Kind.FOOD) move(Page.Nutrition) else add(kind, "")
                        }) { Text(if (kind == Kind.FOOD) "Find food" else kind.title) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { quickLog = false }) { Text("Close") } },
        )
        editor?.let { config ->
            EntryDialog(config, state.today, onDismiss = { editor = null },
                onSave = { model.save(it); editor = null }, onDelete = { model.delete(it); editor = null })
        }
    }
}

@Composable
private fun DayNavigation(date: LocalDate, today: LocalDate, select: (LocalDate) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { select(date.minusDays(1)) }) { Text("‹ Previous") }
        TextButton(onClick = { picking = true }) { Text(date.displayDate()) }
        TextButton(onClick = { select(date.plusDays(1)) }, enabled = date < today) { Text("Next ›") }
    }
    if (picking) DateDialog(date, today, { picking = false }) {
        select(it)
        picking = false
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateDialog(date: LocalDate, today: LocalDate, dismiss: () -> Unit, select: (LocalDate) -> Unit) {
    val picker = rememberDatePickerState(initialSelectedDateMillis = date.toEpochDay() * 86_400_000L,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= today.toEpochDay() * 86_400_000L
            override fun isSelectableYear(year: Int) = year <= today.year
        })
    DatePickerDialog(onDismissRequest = dismiss, confirmButton = {
        TextButton(onClick = { picker.selectedDateMillis?.let { select(LocalDate.ofEpochDay(Math.floorDiv(it, 86_400_000L))) } }) {
            Text("Select")
        }
    }, dismissButton = {
        TextButton(onClick = dismiss) { Text("Cancel") }
    }) { DatePicker(state = picker) }
}
