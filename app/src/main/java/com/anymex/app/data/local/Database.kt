package com.anymex.app.data.local

import android.content.Context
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
import kotlinx.coroutines.flow.Flow

/** One row of the user's MAL list. [type] is MediaType.name. */
@Entity(tableName = "entries", primaryKeys = ["type", "malId"])
data class EntryEntity(
    val type: String,
    val malId: Long,
    val title: String,
    val cover: String?,
    /** Raw MAL status, e.g. watching, reading, plan_to_watch, completed, on_hold, dropped. */
    val status: String,
    val score: Int,
    val progress: Int,
    /** Episode/chapter count; 0 when unknown (still airing/publishing). */
    val total: Int,
    val updatedAt: String?,
    /** Edited locally, not yet pushed to MAL (used from phase 3). Sync never overwrites these. */
    val pendingSync: Boolean = false,
)

@Dao
interface EntryDao {
    @Query("SELECT * FROM entries WHERE type = :type AND status IN (:statuses) ORDER BY title COLLATE NOCASE")
    fun observe(type: String, statuses: List<String>): Flow<List<EntryEntity>>

    @Query("SELECT malId FROM entries WHERE type = :type AND pendingSync = 1")
    suspend fun pendingIds(type: String): List<Long>

    @Query("DELETE FROM entries WHERE type = :type AND pendingSync = 0")
    suspend fun deleteSynced(type: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(items: List<EntryEntity>)

    @Query("SELECT * FROM entries WHERE type = :type AND malId = :id")
    suspend fun get(type: String, id: Long): EntryEntity?

    @Update
    suspend fun update(e: EntryEntity)

    @Query("SELECT * FROM entries WHERE pendingSync = 1")
    suspend fun pending(): List<EntryEntity>

    /** Clear the pending flag only if the row still holds what was pushed (no newer tap). */
    @Query("UPDATE entries SET pendingSync = 0 WHERE type = :type AND malId = :id AND progress = :progress AND status = :status AND score = :score")
    suspend fun markSynced(type: String, id: Long, progress: Int, status: String, score: Int)

    /**
     * +1 episode/chapter, saved locally and flagged for push. A planned entry becomes
     * watching/reading; reaching the last episode/chapter marks it completed.
     */
    @Transaction
    suspend fun increment(type: String, id: Long): Boolean {
        val e = get(type, id) ?: return false
        if (e.total > 0 && e.progress >= e.total) return false
        val p = e.progress + 1
        val active = if (type == "Anime") "watching" else "reading"
        val status = when {
            e.total > 0 && p >= e.total -> "completed"
            e.status.startsWith("plan_to") -> active
            else -> e.status
        }
        update(e.copy(progress = p, status = status, pendingSync = true))
        return true
    }

    @Query("SELECT * FROM entries WHERE type = :type AND malId = :id")
    fun observeOne(type: String, id: Long): Flow<EntryEntity?>

    @Query("SELECT malId FROM entries WHERE type = :type")
    fun observeIds(type: String): Flow<List<Long>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(e: EntryEntity)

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

@Database(entities = [EntryEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun entries(): EntryDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "anymex.db").build()
    }
}
