package com.anymex.app.data

import com.anymex.app.data.local.EntryEntity
import com.anymex.app.data.remote.Node
import java.io.File
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** Small JSON files in the app's cache folder; Android may clear them when space runs low. */
class DiskCache(private val dir: File, private val json: Json) {
    @Serializable
    private class Stamped(val at: Long, val body: String)

    fun <T> read(name: String, serializer: KSerializer<T>, maxAgeMs: Long = Long.MAX_VALUE): T? = runCatching {
        val f = File(dir, name)
        if (!f.exists()) return null
        val s = json.decodeFromString(Stamped.serializer(), f.readText())
        if (System.currentTimeMillis() - s.at > maxAgeMs) null else json.decodeFromString(serializer, s.body)
    }.getOrNull()

    /** How old a saved file is, or null if there isn't one. */
    fun ageMs(name: String): Long? = runCatching {
        val f = File(dir, name)
        if (!f.exists()) return null
        System.currentTimeMillis() - json.decodeFromString(Stamped.serializer(), f.readText()).at
    }.getOrNull()

    /** Space the saved files take, in bytes. */
    fun sizeBytes(): Long = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    fun <T> write(name: String, serializer: KSerializer<T>, value: T) {
        runCatching {
            dir.mkdirs()
            val body = json.encodeToString(serializer, value)
            File(dir, name).writeText(json.encodeToString(Stamped.serializer(), Stamped(System.currentTimeMillis(), body)))
        }
    }

    fun clear() {
        dir.deleteRecursively()
    }
}

/** One Discover shelf. */
@Serializable
data class Shelf(val title: String, val items: List<Node>)

val ShelvesSerializer: KSerializer<List<Shelf>> = ListSerializer(Shelf.serializer())

/** Backup file: the whole list, both sides. */
@Serializable
data class BackupFile(val app: String = "AnymeX", val version: Int = 1, val entries: List<BackupEntry>)

@Serializable
data class BackupEntry(
    val type: String,
    val malId: Long,
    val title: String,
    val cover: String? = null,
    val status: String,
    val score: Int = 0,
    val progress: Int = 0,
    val total: Int = 0,
    val updatedAt: String? = null,
    val meta: String = "",
    val airing: Boolean = false,
    val broadcast: String = "",
)

fun EntryEntity.toBackup() = BackupEntry(type, malId, title, cover, status, score, progress, total, updatedAt, meta, airing, broadcast)

fun BackupEntry.toEntity() = EntryEntity(
    type = type, malId = malId, title = title, cover = cover, status = status, score = score, progress = progress,
    total = total, updatedAt = updatedAt, pendingSync = true, meta = meta, airing = airing, broadcast = broadcast,
)
