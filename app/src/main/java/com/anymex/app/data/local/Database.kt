package com.anymex.app.data.local

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/** Local marker for "removed, waiting to be deleted on MAL". Never sent to MAL as a status. */
const val STATUS_REMOVED = "removed"

/** One row of the user's MAL list. [type] is MediaType.name. */
@Entity(tableName = "entries", primaryKeys = ["type", "malId"])
data class EntryEntity(
    val type: String,
    val malId: Long,
    val title: String,
    val cover: String?,
    /** Raw MAL status (watching, reading, plan_to_watch, completed, on_hold, dropped) or [STATUS_REMOVED]. */
    val status: String,
    val score: Int,
    val progress: Int,
    /** Episode/chapter count; 0 when unknown. */
    val total: Int,
    val updatedAt: String?,
    /** Edited locally, not yet pushed to MAL. Sync never overwrites these. */
    val pendingSync: Boolean = false,
    /** e.g. "TV · 2017 fall" */
    @ColumnInfo(defaultValue = "") val meta: String = "",
    /** Still airing / publishing. */
    @ColumnInfo(defaultValue = "0") val airing: Boolean = false,
    /** MAL broadcast slot in JST, "saturday 23:30"; "" when unknown. */
    @ColumnInfo(defaultValue = "") val broadcast: String = "",
)

@Dao
interface EntryDao {
    @Query("SELECT * FROM entries WHERE type = :type AND status IN (:statuses) ORDER BY title COLLATE NOCASE")
    fun observe(type: String, statuses: List<String>): Flow<List<EntryEntity>>

    @Query("SELECT * FROM entries WHERE type = :type AND malId = :id AND status != 'removed'")
    fun observeOne(type: String, id: Long): Flow<EntryEntity?>

    @Query("SELECT * FROM entries WHERE status != 'removed'")
    fun observeAll(): Flow<List<EntryEntity>>

    @Query("SELECT malId FROM entries WHERE type = :type AND status != 'removed'")
    fun observeIds(type: String): Flow<List<Long>>

    @Query("SELECT * FROM entries WHERE type = :type AND malId = :id")
    suspend fun get(type: String, id: Long): EntryEntity?

    @Update
    suspend fun update(e: EntryEntity)

    @Upsert
    suspend fun upsert(e: EntryEntity)

    @Query("SELECT * FROM entries WHERE pendingSync = 1")
    suspend fun pending(): List<EntryEntity>

    /** Clear the pending flag only if the row still holds what was pushed (no newer edit). */
    @Query("UPDATE entries SET pendingSync = 0 WHERE type = :type AND malId = :id AND progress = :progress AND status = :status AND score = :score")
    suspend fun markSynced(type: String, id: Long, progress: Int, status: String, score: Int)

    @Query("DELETE FROM entries WHERE type = :type AND malId = :id AND status = 'removed'")
    suspend fun deleteRemoved(type: String, id: Long)

    @Query("SELECT malId FROM entries WHERE type = :type AND pendingSync = 1")
    suspend fun pendingIds(type: String): List<Long>

    @Query("DELETE FROM entries WHERE type = :type AND pendingSync = 0")
    suspend fun deleteSynced(type: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(items: List<EntryEntity>)

    @Query("DELETE FROM entries")
    suspend fun clear()

    /** Replace the cached list with MAL's, keeping rows that have unsynced local edits. */
    @Transaction
    suspend fun replaceFromRemote(type: String, items: List<EntryEntity>) {
        val pending = pendingIds(type).toSet()
        deleteSynced(type)
        insertAll(items.filter { it.malId !in pending })
    }
}

private val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE entries ADD COLUMN meta TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE entries ADD COLUMN airing INTEGER NOT NULL DEFAULT 0")
    }
}

private val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE entries ADD COLUMN broadcast TEXT NOT NULL DEFAULT ''")
    }
}

private val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS watch_log (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, at INTEGER NOT NULL, " +
                "type TEXT NOT NULL, malId INTEGER NOT NULL, title TEXT NOT NULL, delta INTEGER NOT NULL, finished INTEGER NOT NULL)",
        )
    }
}

@Database(entities = [EntryEntity::class, WatchLog::class], version = 4, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun entries(): EntryDao
    abstract fun watchLog(): WatchLogDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "anymex.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .build()
    }
}

/** One progress step the user made in this app (for streaks, recaps and badges). */
@Entity(tableName = "watch_log")
data class WatchLog(
    @androidx.room.PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Epoch millis. */
    val at: Long,
    val type: String,
    val malId: Long,
    val title: String,
    /** Episodes/chapters added by this step. */
    val delta: Int,
    /** This step completed the title. */
    val finished: Boolean,
)

@Dao
interface WatchLogDao {
    @Insert
    suspend fun insert(row: WatchLog)

    @Query("SELECT * FROM watch_log ORDER BY at DESC")
    fun observeAll(): Flow<List<WatchLog>>
}
