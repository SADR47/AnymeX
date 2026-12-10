package com.anymex.app.data

import androidx.room.withTransaction
import com.anymex.app.data.auth.AuthStore
import com.anymex.app.data.auth.NotLoggedInException
import com.anymex.app.data.local.AppDatabase
import com.anymex.app.data.local.EntryEntity
import com.anymex.app.data.local.STATUS_REMOVED
import com.anymex.app.data.local.WatchLog
import com.anymex.app.data.remote.HttpStatusException
import com.anymex.app.data.remote.ListItem
import com.anymex.app.data.remote.MalApi
import com.anymex.app.data.remote.Me
import com.anymex.app.data.remote.Node
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.Instant

/** Library tabs, in the MAL app's order. */
enum class ListFilter { Watching, Completed, OnHold, Dropped, Planned }

fun ListFilter.malStatus(type: MediaType): String = when (this) {
    ListFilter.Watching -> if (type == MediaType.Anime) "watching" else "reading"
    ListFilter.Completed -> "completed"
    ListFilter.OnHold -> "on_hold"
    ListFilter.Dropped -> "dropped"
    ListFilter.Planned -> if (type == MediaType.Anime) "plan_to_watch" else "plan_to_read"
}

fun ListFilter.label(type: MediaType): String = when (this) {
    ListFilter.Watching -> if (type == MediaType.Anime) "Watching" else "Reading"
    ListFilter.Completed -> "Completed"
    ListFilter.OnHold -> "On hold"
    ListFilter.Dropped -> "Dropped"
    ListFilter.Planned -> "Planned"
}

fun MediaType.unit(): String = if (this == MediaType.Anime) "ep" else "ch"

private fun now(): String = Instant.now().toString()

class LibraryRepository(
    private val db: AppDatabase,
    private val api: MalApi,
    private val authStore: AuthStore,
    private val scope: CoroutineScope,
    private val schedulePush: () -> Unit,
) {
    private val dao get() = db.entries()
    private val logDao get() = db.watchLog()

    /** Progress steps made in this app, newest first. */
    val log: Flow<List<WatchLog>> get() = logDao.observeAll()

    /** Every entry on both lists. */
    fun all(): Flow<List<EntryEntity>> = dao.observeAll()

    private var seasonCache: List<Node>? = null
    suspend fun seasonal(): List<Node> = seasonCache ?: run {
        val d = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Tokyo"))
        val season = when (d.monthValue) { in 1..3 -> "winter"; in 4..6 -> "spring"; in 7..9 -> "summer"; else -> "fall" }
        api.seasonal(d.year, season).also { seasonCache = it }
    }

    /** Someone else's public MAL anime list. */
    suspend fun userList(user: String): List<ListItem> = api.userList(user)

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing

    private val _hasSynced = MutableStateFlow(false)
    val hasSynced: StateFlow<Boolean> = _hasSynced

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    /** Watching is sorted by most recently updated, like MAL; other tabs by title. */
    fun entries(type: MediaType, filter: ListFilter): Flow<List<EntryEntity>> =
        dao.observe(type.name, listOf(filter.malStatus(type))).map { list ->
            if (filter == ListFilter.Watching) list.sortedByDescending { it.updatedAt.orEmpty() } else list
        }

    fun entry(type: MediaType, id: Long): Flow<EntryEntity?> = dao.observeOne(type.name, id)

    fun idsInList(type: MediaType): Flow<Set<Long>> = dao.observeIds(type.name).map { it.toSet() }

    suspend fun search(type: MediaType, query: String): List<Node> = api.search(type, query)

    suspend fun details(type: MediaType, id: Long): Node = api.details(type, id)

    private val rankingCache = mutableMapOf<MediaType, List<Node>>()
    suspend fun discover(type: MediaType): List<Node> =
        rankingCache[type] ?: api.ranking(type).also { rankingCache[type] = it }

    private var profileCache: Me? = null
    fun cachedProfile(): Me? = profileCache
    suspend fun profile(): Me = api.me().also { profileCache = it }

    /** Pull both lists from MAL into Room. Overlapping calls are ignored. */
    fun sync() {
        if (_syncing.value) return
        _syncing.value = true
        schedulePush()
        scope.launch {
            try {
                _error.value = null
                // Push local edits first so the pull below doesn't bring back older values.
                try { pushPending() } catch (_: IOException) { }
                runCatching { api.me().name }.getOrNull()?.let { authStore.saveUsername(it) }
                for (type in MediaType.entries) {
                    val items = api.myList(type).map { it.toEntity(type) }
                    dao.replaceFromRemote(type.name, items)
                }
            } catch (_: NotLoggedInException) {
                // Auth state flips to logged out; the login screen takes over.
            } catch (_: IOException) {
                _error.value = "Couldn't reach MyAnimeList. Pull down to retry."
            } catch (e: Exception) {
                _error.value = "Sync failed: ${e.message}"
            } finally {
                _syncing.value = false
                _hasSynced.value = true
            }
        }
    }

    /**
     * +1 episode/chapter, saved locally and queued for MAL. A planned entry starts watching;
     * reaching the last one completes it. Returns the row as it was, for Undo.
     */
    suspend fun increment(type: MediaType, id: Long): EntryEntity? {
        val before = db.withTransaction {
            val e = dao.get(type.name, id) ?: return@withTransaction null
            if (e.status == STATUS_REMOVED || (e.total > 0 && e.progress >= e.total)) return@withTransaction null
            val p = e.progress + 1
            val status = when {
                e.total > 0 && p >= e.total -> "completed"
                e.status.startsWith("plan_to") -> ListFilter.Watching.malStatus(type)
                else -> e.status
            }
            dao.update(e.copy(progress = p, status = status, pendingSync = true, updatedAt = now()))
            e
        }
        if (before != null) {
            val done = before.total > 0 && before.progress + 1 >= before.total
            logDao.insert(WatchLog(at = System.currentTimeMillis(), type = type.name, malId = id, title = before.title, delta = 1, finished = done))
            schedulePush()
        }
        return before
    }

    /** Undo: put a row back exactly as it was. */
    fun restore(previous: EntryEntity) {
        scope.launch {
            dao.update(previous.copy(pendingSync = true))
            schedulePush()
        }
    }

    /** Add to the list as Planned. */
    fun add(type: MediaType, node: Node) {
        scope.launch {
            db.withTransaction {
                val existing = dao.get(type.name, node.id)
                if (existing == null || existing.status == STATUS_REMOVED) {
                    dao.upsert(
                        EntryEntity(
                            type = type.name, malId = node.id, title = node.title, cover = node.cover,
                            status = ListFilter.Planned.malStatus(type), score = 0, progress = 0,
                            total = node.total(type), updatedAt = now(), pendingSync = true,
                            meta = node.meta(), airing = node.airing, broadcast = node.broadcastKey,
                        ),
                    )
                }
            }
            schedulePush()
        }
    }

    /** Save from the editor. */
    fun save(type: MediaType, id: Long, status: String, progress: Int, score: Int) = edit(type, id) {
        val p = if (it.total > 0) progress.coerceIn(0, it.total) else progress.coerceAtLeast(0)
        it.copy(status = status, progress = p, score = score.coerceIn(0, 10))
    }

    /** Remove from the list; deleted on MAL in the background. */
    fun remove(type: MediaType, id: Long) = edit(type, id) { it.copy(status = STATUS_REMOVED) }

    private fun edit(type: MediaType, id: Long, change: (EntryEntity) -> EntryEntity) {
        scope.launch {
            val changed = db.withTransaction {
                val e = dao.get(type.name, id) ?: return@withTransaction false
                val n = change(e)
                if (n == e) return@withTransaction false
                dao.update(n.copy(pendingSync = true, updatedAt = now()))
                val delta = (n.progress - e.progress).coerceAtLeast(0)
                val finished = n.status == "completed" && e.status != "completed"
                if (delta > 0 || finished) {
                    logDao.insert(WatchLog(at = System.currentTimeMillis(), type = e.type, malId = e.malId, title = e.title, delta = delta, finished = finished))
                }
                true
            }
            if (changed) schedulePush()
        }
    }

    /** Push every pending edit. Throws IOException on network trouble so the worker retries. */
    suspend fun pushPending() {
        repeat(5) {
            val rows = dao.pending()
            if (rows.isEmpty()) return
            for (e in rows) {
                val type = MediaType.valueOf(e.type)
                try {
                    if (e.status == STATUS_REMOVED) api.deleteListStatus(type, e.malId)
                    else api.updateListStatus(type, e.malId, e.status, e.progress, e.score)
                } catch (ex: HttpStatusException) {
                    // 5xx/429: try again later. Other 4xx: MAL rejected it; drop the edit, next sync corrects it.
                    if (ex.code >= 500 || ex.code == 429) throw ex
                }
                if (e.status == STATUS_REMOVED) dao.deleteRemoved(e.type, e.malId)
                else dao.markSynced(e.type, e.malId, e.progress, e.status, e.score)
            }
        }
    }

    suspend fun clearLocal() = dao.clear()

    private fun ListItem.toEntity(type: MediaType) = EntryEntity(
        type = type.name,
        malId = node.id,
        title = node.title,
        cover = node.cover,
        status = listStatus.status,
        score = listStatus.score,
        progress = (if (type == MediaType.Anime) listStatus.episodesWatched else listStatus.chaptersRead) ?: 0,
        total = node.total(type),
        updatedAt = listStatus.updatedAt,
        meta = node.meta(),
        airing = node.airing,
        broadcast = node.broadcastKey,
    )
}
