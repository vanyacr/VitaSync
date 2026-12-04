package dev.vitasync.data

import android.content.Context
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.withTransaction
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.vitasync.domain.DashboardCard
import dev.vitasync.domain.widgetWaterAmounts
import dev.vitasync.domain.Entry
import dev.vitasync.domain.Kind
import dev.vitasync.domain.Settings
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private val Context.settingsStore by preferencesDataStore("vitasync")
private val configKey = stringPreferencesKey("encrypted_settings")
private const val CONFIG_HEADER = "settings-v1"

@Singleton
class Repository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: VitaDatabase,
    private val vault: Vault,
) {
    private val dao = db.entries()
    private val writes = Mutex()
    val entries = dao.observe().map { snapshot() }.flowOn(Dispatchers.IO)
    val settings = context.settingsStore.data.map { writes.withLock { readSettings() } }.flowOn(Dispatchers.IO)

    private suspend fun readSettings(): Settings {
        val value = context.settingsStore.data.first()[configKey] ?: return Settings()
        return settingsFromJson(JSONObject(vault.open(Base64.decode(value, Base64.NO_WRAP), CONFIG_HEADER)))
    }

    suspend fun addWidgetWater() = withContext(Dispatchers.IO) {
        writes.withLock {
            val current = readSettings()
            if (current.onboarded && !current.biometric) {
                storeEntry(Entry(Kind.WATER, LocalDate.now(), "Water", mapOf("ml" to current.widgetWaterMl.toDouble())))
            }
        }
    }

    private suspend fun storeEntry(entry: Entry) {
        require(entry.values.values.all { it.isFinite() && it >= 0 })
        val id = when (entry.kind) {
            Kind.DONE -> "DONE:" + entry.group + ":" + entry.date
            Kind.WEIGHT, Kind.SLEEP, Kind.CHECK_IN, Kind.CYCLE -> entry.kind.name + ":" + entry.date
            else -> entry.id
        }
        if (entry.id != id && entry.id.startsWith(entry.kind.name + ":")) dao.delete(listOf(entry.id))
        val row = StoredEntry(id, entry.date.toEpochDay(), entry.kind.name, entry.created, byteArrayOf())
        dao.put(listOf(row.copy(payload = vault.seal(entry.json().toString(), row.header()))))
    }

    suspend fun snapshot() = withContext(Dispatchers.IO) {
        writes.withLock { dao.snapshot().mapNotNull(::decode) }
    }

    suspend fun saveSettings(settings: Settings) = withContext(Dispatchers.IO) {
        writes.withLock {
            writeSettings(settings)
        }
    }

    suspend fun updateSettings(change: (Settings) -> Settings) = withContext(Dispatchers.IO) {
        writes.withLock { writeSettings(change(readSettings())) }
    }

    private suspend fun writeSettings(settings: Settings) {
        val encrypted = vault.seal(settings.json().toString(), CONFIG_HEADER)
        context.settingsStore.edit { it[configKey] = Base64.encodeToString(encrypted, Base64.NO_WRAP) }
    }

    suspend fun save(vararg entries: Entry) = withContext(Dispatchers.IO) {
        writes.withLock {
            db.withTransaction { entries.forEach { storeEntry(it) } }
        }
    }

    suspend fun delete(entry: Entry) = withContext(Dispatchers.IO) {
        writes.withLock {
            db.withTransaction {
                val related = if (entry.kind == Kind.HABIT) {
                    dao.snapshot().filter { it.kind == Kind.DONE.name && it.id.startsWith("DONE:" + entry.id + ":") }
                        .map { it.id }
                } else emptyList()
                dao.delete(related + entry.id)
            }
        }
    }

    suspend fun seedDemo(entries: List<Entry>) = withContext(Dispatchers.IO) {
        writes.withLock {
            db.withTransaction {
                check(dao.snapshot().isEmpty())
                entries.forEach { storeEntry(it) }
            }
        }
    }

    suspend fun export(): String = withContext(Dispatchers.IO) {
        writes.withLock {
            val records = dao.snapshot().mapNotNull(::decode)
            JSONObject().put("format", 1).put("settings", readSettings().json())
                .put("entries", JSONArray(records.map { it.json() })).toString(2)
        }
    }

    suspend fun wipe() = withContext(Dispatchers.IO) {
        writes.withLock {
            dao.clear()
            context.settingsStore.edit { it.clear() }
            vault.eraseKey()
        }
    }

    private fun decode(row: StoredEntry): Entry? {
        val kind = Kind.entries.firstOrNull { it.name == row.kind } ?: return null
        return entryFromJson(JSONObject(vault.open(row.payload, row.header())))
            .copy(id = row.id, date = LocalDate.ofEpochDay(row.day), kind = kind, created = row.created)
    }
}

private fun Entry.json(): JSONObject = JSONObject()
    .put("id", id).put("date", date.toString()).put("kind", kind.name).put("created", created)
    .put("name", name).put("note", note).put("group", group).put("values", JSONObject(values))
    .put("children", JSONArray(children.map { it.json() }))

private fun entryFromJson(data: JSONObject): Entry {
    val values = data.getJSONObject("values")
    val children = data.optJSONArray("children") ?: JSONArray()
    return Entry(
        kind = Kind.valueOf(data.getString("kind")), date = LocalDate.parse(data.getString("date")),
        name = data.getString("name"), values = values.keys().asSequence().associateWith { values.getDouble(it) },
        note = data.optString("note"), group = data.optString("group"),
        children = List(children.length()) { entryFromJson(children.getJSONObject(it)) },
        id = data.getString("id"), created = data.getLong("created"),
    )
}

private fun Settings.json() = JSONObject().apply {
    put("name", name); put("kcal", kcal); put("protein", protein); put("carbs", carbs); put("fat", fat); put("fibre", fibre)
    put("water", water); put("steps", steps); put("startingWeight", startingWeight); put("goalWeight", goalWeight)
    put("challengeStart", challengeStart?.toString()); put("challengeTitle", challengeTitle)
    put("reminderHours", reminderHours); put("cycleEnabled", cycleEnabled); put("privateWidgets", privateWidgets)
    put("dashboardOrder", JSONArray(dashboardOrder.map { it.name }))
    put("hiddenDashboardCards", JSONArray(hiddenDashboardCards.map { it.name }))
    put("widgetWaterMl", widgetWaterMl); put("sleepHours", sleepHours)
    put("favoriteFoods", JSONArray(favoriteFoods.toList()))
    put("secureScreen", secureScreen); put("biometric", biometric); put("theme", theme); put("onboarded", onboarded)
}

private fun JSONObject.stringList(key: String): List<String> = optJSONArray(key)?.let { values ->
    (0 until values.length()).mapNotNull { index -> values.optString(index).takeIf { it.isNotBlank() } }
} ?: emptyList()

private fun JSONObject.cardList(key: String) = stringList(key).mapNotNull { name ->
    DashboardCard.entries.firstOrNull { it.name == name }
}

private fun settingsFromJson(json: JSONObject) = Settings(
    dashboardOrder = (json.cardList("dashboardOrder") + DashboardCard.entries).distinct(),
    hiddenDashboardCards = json.cardList("hiddenDashboardCards").toSet(),
    widgetWaterMl = json.optInt("widgetWaterMl").takeIf { it in widgetWaterAmounts } ?: 250,
    sleepHours = json.optDouble("sleepHours", 8.0).takeIf { it in 1.0..24.0 } ?: 8.0,
    favoriteFoods = json.stringList("favoriteFoods").toSet(),
    name = json.optString("name"), kcal = json.optInt("kcal", 2000), protein = json.optInt("protein", 75),
    carbs = json.optInt("carbs", 250), fat = json.optInt("fat", 65), fibre = json.optInt("fibre", 28),
    water = json.optInt("water", 2000), steps = json.optInt("steps", 8000),
    startingWeight = json.optDouble("startingWeight").takeIf { it.isFinite() },
    goalWeight = json.optDouble("goalWeight").takeIf { it.isFinite() },
    challengeStart = json.optString("challengeStart").takeIf { it.isNotBlank() }?.let(LocalDate::parse),
    challengeTitle = json.optString("challengeTitle", "90 days of small steps"),
    reminderHours = json.optInt("reminderHours"), cycleEnabled = json.optBoolean("cycleEnabled"),
    privateWidgets = json.optBoolean("privateWidgets", true), secureScreen = json.optBoolean("secureScreen"),
    biometric = json.optBoolean("biometric"), theme = json.optString("theme", "System"), onboarded = json.optBoolean("onboarded"),
)
