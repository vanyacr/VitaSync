package dev.vitasync.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "entries", indices = [Index(value = ["day", "kind"])])
data class StoredEntry(
    @PrimaryKey val id: String,
    val day: Long,
    val kind: String,
    val created: Long,
    val payload: ByteArray,
) {
    fun header() = listOf(id, day, kind, created).joinToString("|")
}

@Dao
interface EntryDao {
    @Query("SELECT 1 FROM entries LIMIT 1")
    fun observe(): Flow<Int?>

    @Query("SELECT * FROM entries ORDER BY day DESC, created DESC")
    suspend fun snapshot(): List<StoredEntry>

    @Query("SELECT * FROM entries WHERE id = :id LIMIT 1")
    suspend fun byId(id: String): StoredEntry?

    @Upsert suspend fun put(rows: List<StoredEntry>)
    @Query("DELETE FROM entries WHERE id IN (:ids)") suspend fun delete(ids: List<String>)
    @Query("DELETE FROM entries") suspend fun clear()
}

@Database(entities = [StoredEntry::class], version = 2, exportSchema = true)
abstract class VitaDatabase : RoomDatabase() {
    abstract fun entries(): EntryDao

    companion object {
        val secureDeletion = object : Callback() {
            override fun onOpen(db: SupportSQLiteDatabase) {
                db.query("PRAGMA secure_delete = ON").use { it.moveToFirst() }
            }
        }


        val migration1To2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_entries_day_kind ON entries(day, kind)")
            }
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
object StorageModule {
    @Provides @Singleton
    fun database(@ApplicationContext context: Context): VitaDatabase =
        Room.databaseBuilder(context, VitaDatabase::class.java, "vitasync.db")
            .addMigrations(VitaDatabase.migration1To2)
            .addCallback(VitaDatabase.secureDeletion)
            .build()
}

@Singleton
class Vault @Inject constructor() {
    private val alias = "vitasync.payload.v1"
    private val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    @Synchronized fun seal(text: String, header: String): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val key = store.getKey(alias, null) as? SecretKey
            ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
                .apply {
                    init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                        .setKeySize(256)
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .build())
                }.generateKey()
        cipher.init(Cipher.ENCRYPT_MODE, key)
        cipher.updateAAD(header.toByteArray())
        return cipher.iv + cipher.doFinal(text.toByteArray())
    }

    @Synchronized fun open(payload: ByteArray, header: String): String {
        require(payload.size >= 28)
        val key = checkNotNull(store.getKey(alias, null) as? SecretKey)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, payload.copyOfRange(0, 12)))
        cipher.updateAAD(header.toByteArray())
        return cipher.doFinal(payload, 12, payload.size - 12).decodeToString()
    }

    @Synchronized fun eraseKey() = store.deleteEntry(alias)
}
