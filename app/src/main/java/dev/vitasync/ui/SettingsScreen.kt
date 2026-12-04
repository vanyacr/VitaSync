package dev.vitasync.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.vitasync.BackupDocument
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import dev.vitasync.WellnessViewModel
import dev.vitasync.domain.Settings
import dev.vitasync.domain.widgetWaterAmounts
import java.time.LocalDate

@Composable
fun Onboarding(settings: Settings, model: WellnessViewModel, snackbar: SnackbarHostState) {
    var name by rememberSaveable { mutableStateOf("") }
    var configuring by rememberSaveable { mutableStateOf(false) }
    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { inset ->
        Column(Modifier.fillMaxSize().padding(inset).verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Spacer(Modifier.height(22.dp))
            Text("VitaSync", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            Text("Build a daily rhythm", style = MaterialTheme.typography.headlineLarge)
            Text("Keep meals, movement and personal check-ins together on this device.")
            Panel(Modifier.fillMaxWidth(), MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer) {
                OutlinedTextField(value = name, onValueChange = { name = it.take(40) }, label = { Text("First name (optional)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Set your own daily tracking targets. You can update them in Settings.")
                Button(onClick = { configuring = true }) { Text("Set daily targets") }
                TextButton(onClick = { model.settings(settings.copy(name = name.trim(), onboarded = true)) }) { Text("Use default targets") }
            }
        }
    }
    if (configuring) GoalsDialog(settings.copy(name = name.trim(), onboarded = true), { configuring = false }) {
        model.settings(it)
        configuring = false
    }
}

@Composable
fun SettingsScreen(settings: Settings, empty: Boolean, model: WellnessViewModel,
    authenticate: (() -> Unit) -> Unit, hasBiometrics: () -> Boolean) {
    var goals by remember { mutableStateOf(false) }
    var wipe by remember { mutableStateOf(false) }
    var demo by remember { mutableStateOf(false) }
    var export by remember { mutableStateOf(false) }
    var challenge by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) model.export(uri)
    }
    val backupDocument by model.backupDocument.collectAsStateWithLifecycle()
    val createBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) {
        if (it != null) model.backupDocument.value = BackupDocument(it, restore = false)
    }
    val restoreBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        if (it != null) model.backupDocument.value = BackupDocument(it, restore = true)
    }
    var pendingReminder by rememberSaveable { mutableIntStateOf(0) }
    val reloadSettings by rememberUpdatedState(settings)
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted && pendingReminder > 0) model.settings(reloadSettings.copy(reminderHours = pendingReminder))
        else model.notice.value = "Hydration reminders need Android notification permission."
        pendingReminder = 0
    }
    Panel(Modifier.fillMaxWidth()) {
        Section("Profile and goals", "Edit") { goals = true }
        Text(settings.name.ifBlank { "Your profile" }, style = MaterialTheme.typography.titleMedium)
        Text(settings.water.toString() + " ml water · " + settings.steps + " steps · " + settings.kcal + " kcal per day")
        Picker("Sleep goal", settings.sleepHours.pretty() + " h",
            (5..12).map { it.toString() + " h" }) { value ->
            model.updatePreferences { it.copy(sleepHours = value.substringBefore(' ').toDouble()) }
        }
        Picker("Theme", settings.theme, listOf("System", "Light", "Dark")) { model.settings(settings.copy(theme = it)) }
        Toggle("Menstrual cycle logging", settings.cycleEnabled) { model.settings(settings.copy(cycleEnabled = it)) }
    }
    Panel(Modifier.fillMaxWidth()) {
        Section("Hydration reminders")
        Picker("Quick-add size", settings.widgetWaterMl.toString() + " ml",
            widgetWaterAmounts.map { it.toString() + " ml" }) { value ->
            model.updatePreferences { it.copy(widgetWaterMl = value.substringBefore(' ').toInt()) }
        }
        val interval = if (settings.reminderHours == 0) "Off" else "Every " + settings.reminderHours + " hours"
        Picker("Frequency", interval, listOf("Off", "Every 2 hours", "Every 3 hours", "Every 4 hours", "Every 6 hours")) { value ->
            val hours = value.split(' ').getOrNull(1)?.toIntOrNull() ?: 0
            if (hours > 0 && Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                pendingReminder = hours
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else model.settings(settings.copy(reminderHours = hours))
        }
        Empty("Reminders are eligible between 8 AM and 10 PM when your daily target is still open. Android controls delivery timing.")
    }
    Panel(Modifier.fillMaxWidth()) {
        Section("90-day challenge", if (settings.challengeStart == null) "Set up" else "Edit") { challenge = true }
        Text(settings.challengeStart?.let { settings.challengeTitle + " · " + it.displayDate() } ?: "Choose a start date for your challenge.")
    }
    Panel(Modifier.fillMaxWidth()) {
        Section("Privacy")
        Toggle("Hide widget measurements", settings.privateWidgets) { model.settings(settings.copy(privateWidgets = it)) }
        Toggle("Block screenshots", settings.secureScreen) { model.settings(settings.copy(secureScreen = it)) }
        Toggle("Require biometrics", settings.biometric) { enable ->
            if (hasBiometrics()) authenticate { model.settings(reloadSettings.copy(biometric = enable)) }
            else model.notice.value = "Enable a strong biometric in Android settings first."
        }
        Empty("The biometric lock also hides measurements and disables quick logging on home-screen widgets.")
    }
    Panel(Modifier.fillMaxWidth()) {
        Section("Data management")
        TextButton(onClick = { createBackup.launch("VitaSync-" + LocalDate.now() + ".vitasync") }) {
            Text("Create encrypted backup")
        }
        TextButton(onClick = { restoreBackup.launch(arrayOf("*/*")) }) { Text("Restore encrypted backup") }
        Empty("Backups contain your wellness records. Restore adds missing records and keeps the settings on this device.")
        TextButton(onClick = { export = true }) { Text("Export wellness data") }
        if (empty) TextButton(onClick = { demo = true }) { Text("Load synthetic sample data") }
        TextButton(onClick = { wipe = true }) { Text("Delete all local wellness data", color = MaterialTheme.colorScheme.error) }
    }
    backupDocument?.let { document ->
        BackupPasswordDialog(document.restore, dismiss = { model.backupDocument.value = null },
            submit = { password -> model.processBackup(document, password) })
    }
    if (goals) GoalsDialog(settings, { goals = false }) { model.settings(it); goals = false }
    if (challenge) ChallengeDialog(settings, { challenge = false }) { model.settings(it); challenge = false }
    if (wipe) Confirm("Delete all local wellness data?", "This clears your entries and preferences and returns VitaSync to setup.",
        "Delete all", { wipe = false }) { model.wipe(); wipe = false }
    if (demo) Confirm("Load synthetic samples?", "Adds a week of example entries to your empty database.", "Load samples", { demo = false }) {
        model.demo()
        demo = false
    }
    if (export) Confirm("Export readable JSON?", "The file contains your profile, goals, and wellness history. Choose a destination you trust.",
        "Choose location", { export = false }) {
        export = false
        exportLauncher.launch("VitaSync-" + LocalDate.now() + ".json")
    }
}

@Composable
private fun BackupPasswordDialog(restore: Boolean, dismiss: () -> Unit, submit: (CharArray) -> Unit) {
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    val valid = password.length in 12..128 && (restore || password == confirmation)
    AlertDialog(onDismissRequest = dismiss,
        title = { Text(if (restore) "Restore encrypted backup" else "Protect your backup") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Empty(if (restore) "Enter the password used to create this backup."
                    else "Use a unique passphrase of at least 12 characters. Youâ€™ll need it to restore.")
                OutlinedTextField(password, { password = it.take(128) }, label = { Text("Backup passphrase") },
                    singleLine = true, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                if (!restore) OutlinedTextField(confirmation, { confirmation = it.take(128) },
                    label = { Text("Confirm passphrase") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
            }
        },
        confirmButton = { TextButton(enabled = valid, onClick = {
            val secret = password.toCharArray()
            password = ""
            confirmation = ""
            submit(secret)
        }) { Text(if (restore) "Restore records" else "Save backup") } },
        dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } })
}

@Composable
private fun Toggle(title: String, enabled: Boolean, onToggle: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, modifier = Modifier.weight(1f))
        Switch(checked = enabled, onCheckedChange = onToggle)
    }
}

@Composable
private fun Confirm(title: String, message: String, action: String, dismiss: () -> Unit, confirm: () -> Unit) {
    AlertDialog(onDismissRequest = dismiss, title = { Text(title) }, text = { Text(message) },
        confirmButton = { TextButton(onClick = confirm) { Text(action) } },
        dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } })
}

@Composable
private fun ChallengeDialog(settings: Settings, dismiss: () -> Unit, save: (Settings) -> Unit) {
    var title by remember { mutableStateOf(settings.challengeTitle) }
    var date by remember { mutableStateOf(settings.challengeStart ?: LocalDate.now()) }
    var picker by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = dismiss, title = { Text("90-day challenge") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it.take(60) }, label = { Text("Challenge name") }, singleLine = true)
                OutlinedButton(onClick = { picker = true }) { Text("Start date · " + date.displayDate()) }
                if (settings.challengeStart != null) TextButton(onClick = { save(settings.copy(challengeStart = null)) }) { Text("End challenge") }
            }
        },
        confirmButton = { TextButton(enabled = title.isNotBlank(), onClick = {
            save(settings.copy(challengeTitle = title.trim(), challengeStart = date))
        }) { Text("Save") } },
        dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } })
    if (picker) DateDialog(date, LocalDate.now().plusYears(1), { picker = false }) { date = it; picker = false }
}

@Composable
private fun GoalsDialog(settings: Settings, dismiss: () -> Unit, save: (Settings) -> Unit) {
    val captions = listOf("Calories (kcal)", "Protein (g)", "Carbs (g)", "Fat (g)", "Fibre (g)", "Water (ml)", "Steps",
        "Starting weight (kg, optional)", "Goal weight (kg, optional)")
    val limits = listOf(15000, 1000, 2000, 1000, 500, 20000, 150000, 700, 700)
    val fields = remember {
        mutableStateListOf(settings.kcal.toString(), settings.protein.toString(), settings.carbs.toString(),
            settings.fat.toString(), settings.fibre.toString(), settings.water.toString(), settings.steps.toString(),
            settings.startingWeight?.editable().orEmpty(), settings.goalWeight?.editable().orEmpty())
    }
    var name by remember { mutableStateOf(settings.name) }
    var checked by remember { mutableStateOf(false) }
    val parsed = fields.map(::parseNumber)
    val valid = fields.indices.map { index ->
        val value = parsed[index]
        if (index >= 7 && fields[index].isBlank()) true
        else value != null && value >= 1 && value <= limits[index] && (index >= 7 || value % 1 == 0.0)
    }
    AlertDialog(onDismissRequest = dismiss, title = { Text("Your targets") },
        text = {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it.take(40) }, label = { Text("Name (optional)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                captions.forEachIndexed { index, caption ->
                    OutlinedTextField(value = fields[index], onValueChange = { fields[index] = it.take(10) }, label = { Text(caption) },
                        singleLine = true, isError = checked && !valid[index], modifier = Modifier.fillMaxWidth(),
                        supportingText = if (checked && !valid[index]) ({ Text("Enter 1 to " + limits[index]) }) else null,
                        keyboardOptions = KeyboardOptions(keyboardType = if (index < 7) KeyboardType.Number else KeyboardType.Decimal))
                }
            }
        },
        confirmButton = { TextButton(onClick = {
            checked = true
            if (valid.all { it }) {
                val targets = parsed.take(7).map { checkNotNull(it).toInt() }
                save(settings.copy(name = name.trim(), kcal = targets[0], protein = targets[1], carbs = targets[2],
                    fat = targets[3], fibre = targets[4], water = targets[5], steps = targets[6],
                    startingWeight = parsed[7], goalWeight = parsed[8]))
            }
        }) { Text("Save targets") } },
        dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } })
}
