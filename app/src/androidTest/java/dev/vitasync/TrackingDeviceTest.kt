package dev.vitasync

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import dev.vitasync.data.Repository
import dev.vitasync.data.VitaDatabase
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.vitasync.data.Vault
import dev.vitasync.ui.Picker
import dev.vitasync.ui.VitaTheme
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import dev.vitasync.domain.Entry
import dev.vitasync.domain.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember

@RunWith(AndroidJUnit4::class)
class TrackingDeviceTest {
    @get:Rule val compose = createComposeRule()

    @Test fun mealPickerSelectsAndDisplaysMeal() {
        compose.setContent {
            VitaTheme("Light") {
                val selected = remember { mutableStateOf("Breakfast") }
                Picker("Meal", selected.value, listOf("Breakfast", "Lunch")) { selected.value = it }
            }
        }
        compose.onNodeWithText("Meal · Breakfast").performClick()
        compose.onNodeWithText("Lunch").performClick()
        compose.onNodeWithText("Meal · Lunch").assertIsDisplayed()
    }

    @Test fun keystorePayloadUsesRandomIvAndAuthenticatesHeader() {
        val vault = Vault()
        val text = "synthetic test record"
        val header = "device-test." + System.nanoTime()
        val first = vault.seal(text, header)
        val second = vault.seal(text, header)
        assertNotEquals(first.take(12), second.take(12))
        assertFalse(first.decodeToString().contains(text))
        assertEquals(text, vault.open(first, header))
        assertTrue(runCatching { vault.open(first, header + ".changed") }.isFailure)
    }
    @Test fun productionRepositoryOpensSettingsAndEntryFlows() = runBlocking {
        val repository = InstrumentationRegistry.getInstrumentation().targetContext.repository()
        repository.settings.first()
        repository.entries.first()
        Unit
    }

    @Test fun roomRepositoryReplacesOneDailyWeightAndKeepsIndependentWaterEntries() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, VitaDatabase::class.java)
            .addCallback(VitaDatabase.secureDeletion).build()
        try {
            val repository = Repository(context, db, Vault())
            val date = LocalDate.of(2026, 12, 3)
            val first = Entry(Kind.WEIGHT, date, "Weight", mapOf("kg" to 66.0))
            val water = Entry(Kind.WATER, date, "Water", mapOf("ml" to 250.0))
            repository.save(first, first.copy(values = mapOf("kg" to 65.5)), water, water.copy(id = "second-water"))
            val records = repository.snapshot()
            assertEquals(3, records.size)
            assertEquals(65.5, records.single { it.kind == Kind.WEIGHT }.value("kg"), 0.001)
            repository.delete(water)
            assertEquals(2, repository.snapshot().size)
        } finally {
            db.close()
        }
    }

    @Test fun encryptedBackupMergesRecordsAndRejectsWrongPassword() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val source = Room.inMemoryDatabaseBuilder(context, VitaDatabase::class.java).build()
        val target = Room.inMemoryDatabaseBuilder(context, VitaDatabase::class.java).build()
        val password = "emulator fixture password".toCharArray()
        try {
            val from = Repository(context, source, Vault())
            val into = Repository(context, target, Vault())
            val day = LocalDate.of(2026, 1, 1)
            val weight = Entry(Kind.WEIGHT, day, "Weight", mapOf("kg" to 67.0))
            val water = Entry(Kind.WATER, day, "Water", mapOf("ml" to 250.0))
            from.save(weight, water)
            into.save(weight.copy(values = mapOf("kg" to 68.0)))
            val archive = from.backupRecords(password)
            assertTrue(runCatching { into.restoreRecords(archive, "wrong fixture password".toCharArray()) }.isFailure)
            assertEquals(1, into.snapshot().size)
            assertEquals(1, into.restoreRecords(archive, password))
            assertEquals(0, into.restoreRecords(archive, password))
            assertEquals(68.0, into.snapshot().single { it.kind == Kind.WEIGHT }.value("kg"), .001)
            assertEquals(250.0, into.snapshot().single { it.kind == Kind.WATER }.value("ml"), .001)
        } finally {
            password.fill(0.toChar())
            source.close()
            target.close()
        }
    }

    @Test fun roomMigratesExistingRowsAndCreatesIndex() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val filename = "migration-test-" + System.nanoTime() + ".db"
        try {
            context.openOrCreateDatabase(filename, android.content.Context.MODE_PRIVATE, null).use { legacy ->
                legacy.execSQL("CREATE TABLE entries (id TEXT NOT NULL PRIMARY KEY, day INTEGER NOT NULL, kind TEXT NOT NULL, created INTEGER NOT NULL, payload BLOB NOT NULL)")
                legacy.execSQL("INSERT INTO entries VALUES ('legacy', 1, 'WATER', 1000, x'AB')")
                legacy.version = 1
            }
            val migrated = Room.databaseBuilder(context, VitaDatabase::class.java, filename)
                .addMigrations(VitaDatabase.migration1To2)
                .build()
            try {
                assertEquals("legacy", migrated.entries().snapshot().single().id)
                    migrated.openHelper.readableDatabase.query("PRAGMA index_list(entries)").use { cursor ->
                        val names = buildList {
                            while (cursor.moveToNext()) add(cursor.getString(cursor.getColumnIndexOrThrow("name")))
                        }
                        assertTrue("index_entries_day_kind" in names)
                    }
            } finally {
                migrated.close()
            }
        } finally {
            context.deleteDatabase(filename)
        }
    }
}
