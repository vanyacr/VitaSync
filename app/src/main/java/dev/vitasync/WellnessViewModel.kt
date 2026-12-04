package dev.vitasync

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.vitasync.data.Repository
import dev.vitasync.data.PortableBackup
import dev.vitasync.domain.Entry
import dev.vitasync.domain.Kind
import dev.vitasync.domain.Settings
import dev.vitasync.domain.starterFoods
import dev.vitasync.widgets.refreshWidgets
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class BackupDocument(val uri: Uri, val restore: Boolean)

data class WellnessState(
    val settings: Settings? = null,
    val entries: List<Entry> = emptyList(),
    val today: LocalDate = LocalDate.now(),
    val storageUnavailable: Boolean = false,
)

@HiltViewModel
class WellnessViewModel @Inject constructor(
    private val app: Application,
    private val repository: Repository,
) : AndroidViewModel(app) {
    private val clock = MutableStateFlow(LocalDate.now())
    val notice = MutableStateFlow<String?>(null)
    val backupDocument = MutableStateFlow<BackupDocument?>(null)

    fun processBackup(document: BackupDocument, password: CharArray) {
        backupDocument.value = null
        viewModelScope.launch {
            try {
                if (document.restore) {
                    val file = withContext(Dispatchers.IO) {
                        app.contentResolver.openInputStream(document.uri)?.use(PortableBackup::read)
                            ?: error("Unavailable document")
                    }
                    val count = repository.restoreRecords(file, password)
                    notice.value = if (count == 0) "This backup added no new records." else "Restored " + count + " records."
                    refreshWidgets(app)
                } else {
                    val file = repository.backupRecords(password)
                    withContext(Dispatchers.IO) {
                        val output = app.contentResolver.openOutputStream(document.uri, "wt") ?: error("Unavailable document")
                        output.use { it.write(file) }
                    }
                    notice.value = "Encrypted backup saved."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                notice.value = if (document.restore) "Backup could not be restored. Check the password and file."
                    else "Backup could not be saved."
            } finally {
                password.fill(0.toChar())
            }
        }
    }

    val logged = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    val state = combine(repository.settings, repository.entries, clock) { settings, entries, today -> WellnessState(settings, entries, today) }
        .catch { emit(WellnessState(storageUnavailable = true)) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, WellnessState())

    init {
        viewModelScope.launch {
            while (true) {
                clock.value = LocalDate.now()
                delay(15_000)
            }
        }
    }

    fun save(entry: Entry) = mutate("Entry saved", haptic = true) { repository.save(entry) }
    fun delete(entry: Entry) = mutate("Entry deleted") { repository.delete(entry) }
    fun undoWater(date: LocalDate) {
        state.value.entries.firstOrNull { it.kind == Kind.WATER && it.date == date }?.let(::delete)
    }
    fun updatePreferences(change: (Settings) -> Settings) = mutate("Preferences saved") {
        repository.updateSettings(change)
    }

    fun settings(value: Settings) = mutate("Preferences saved") {
        val previousHours = state.value.settings?.reminderHours
        repository.saveSettings(value)
        if (previousHours != value.reminderHours) scheduleReminders(app, value.reminderHours)
    }
    fun wipe() = mutate("Local wellness data cleared") {
        repository.wipe()
        scheduleReminders(app, 0)
    }
    fun export(uri: Uri) = mutate("Wellness data exported", refresh = false) {
        val json = repository.export()
        withContext(Dispatchers.IO) {
            val stream = checkNotNull(app.contentResolver.openOutputStream(uri, "wt"))
            stream.bufferedWriter().use { it.write(json) }
        }
    }
    fun saveRecipe(recipe: Entry) = mutate("Recipe saved") { repository.save(recipe) }

    fun saveMeal(name: String, entries: List<Entry>, date: LocalDate) = mutate("Meal saved") {
        repository.save(Entry(Kind.SAVED_MEAL, date, name, children = entries))
    }
    fun useMeal(saved: Entry, date: LocalDate, group: String) = copyMeal(saved.children, date, group)

    fun copyMeal(entries: List<Entry>, date: LocalDate, group: String) = mutate("Meal added", haptic = true) {
        repository.save(*entries.map {
            it.copy(id = UUID.randomUUID().toString(), date = date, group = group, created = System.currentTimeMillis())
        }.toTypedArray())
    }
    fun demo() = mutate("Synthetic sample entries added") {
        val today = clock.value
        val rows = (0..6).flatMap { offset ->
            val day = today.minusDays(offset.toLong())
            listOf(
                Entry(Kind.WEIGHT, day, "Weight", mapOf("kg" to 67.5 + offset * 0.13), note = "Synthetic sample"),
                Entry(Kind.WATER, day, "Water", mapOf("ml" to 650.0 + offset * 100), note = "Synthetic sample"),
                Entry(Kind.STEPS, day, "Steps", mapOf("steps" to 3100.0 + offset * 550), note = "Synthetic sample"),
            )
        } + Entry(Kind.FOOD, today, "Idli · sample", starterFoods.first().portion(180.0), group = "Breakfast", note = "Estimate · synthetic sample")
        repository.seedDemo(rows)
    }

    private fun mutate(success: String, refresh: Boolean = true, haptic: Boolean = false, operation: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                operation()
                if (haptic) logged.tryEmit(Unit)
                notice.value = success
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                notice.value = "The operation could not be completed. Please try again."
                return@launch
            }
            if (refresh) {
                try {
                    refreshWidgets(app)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    notice.value = success + ". Widget refresh will retry on its next update."
                }
            }
        }
    }
}
