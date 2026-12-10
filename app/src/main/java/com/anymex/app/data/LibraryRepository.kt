package com.anymex.app.data

import com.anymex.app.data.auth.AuthStore
import com.anymex.app.data.auth.NotLoggedInException
import com.anymex.app.data.local.AppDatabase
import com.anymex.app.data.local.EntryEntity
import com.anymex.app.data.remote.ListItem
import com.anymex.app.data.remote.HttpStatusException
import com.anymex.app.data.remote.MalApi
import com.anymex.app.data.remote.Details
import com.anymex.app.data.remote.Node
import androidx.room.withTransaction
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.IOException

/** The four chips the Library shows, mapped to MAL's raw statuses. on_hold has no chip. */
enum class ListFilter { Watching, Planned, Completed, Dropped }

fun ListFilter.malStatuses(type: MediaType): List<String> = when (this) {
    ListFilter.Watching -> listOf(if (type == MediaType.Anime) "watching" else "reading")
    ListFilter.Planned -> listOf(if (type == MediaType.Anime) "plan_to_watch" else "plan_to_read")
    ListFilter.Completed -> listOf("completed")
    ListFilter.Dropped -> listOf("dropped")
}

class LibraryRepository(
    private val db: AppDatabase,
    private val api: MalApi,
    private val authStore: AuthStore,
    private val scope: CoroutineScope,
    private val schedulePush: () -> Unit,
) {
    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    fun entries(type: MediaType, filter: ListFilter): Flow<List<EntryEntity>> =
        db.entries().observe(type.name, filter.malStatuses(type))

    /** Pull both lists from MAL into Room. Safe to call repeatedly; overlapping calls are ignored. */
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
                    db.entries().replaceFromRemote(type.name, items)
                }
            } catch (_: NotLoggedInException) {
                // Auth state flips to logged out; the login screen takes over.
            } catch (e: IOException) {
                _error.value = "Couldn't reach MyAnimeList. Pull down to retry."
            } catch (e: Exception) {
                _error.value = "Sync failed: ${e.message}"
            } finally {
                _syncing.value = false
            }
        }
    }

    /** One tap: +1 locally right away, then push to MAL in the background. */
    fun increment(type: MediaType, id: Long) {
        scope.launch {
            if (db.entries().increment(type.name, id)) schedulePush()
        }
    }

    /** Push every pending edit. Throws IOException on network trouble so the worker retries. */
    suspend fun pushPending() {
        val dao = db.entries()
        repeat(5) {
            val rows = dao.pending()
            if (rows.isEmpty()) return
            for (e in rows) {
                try {
                    api.updateListStatus(MediaType.valueOf(e.type), e.malId, e.status, e.progress, e.score)
                } catch (ex: HttpStatusException) {
                    // 5xx/429: try again later. Other 4xx: MAL rejected it; drop the edit, next sync corrects the row.
                    if (ex.code >= 500 || ex.code == 429) throw ex
                }
                dao.markSynced(e.type, e.malId, e.progress, e.status, e.score)
            }
        }
    }

    fun entry(type: MediaType, id: Long): Flow<EntryEntity?> = db.entries().observeOne(type.name, id)

    fun idsInList(type: MediaType): Flow<Set<Long>> = db.entries().observeIds(type.name).map { it.toSet() }

    suspend fun search(type: MediaType, query: String): List<Node> = api.search(type, query)

    suspend fun details(type: MediaType, id: Long): Details = api.details(type, id)

    /** Add to the list as Planned; saved locally, pushed in the background. */
    fun add(type: MediaType, id: Long, title: String, cover: String?, total: Int) {
        scope.launch {
            db.entries().insert(
                EntryEntity(
                    type = type.name, malId = id, title = title, cover = cover,
                    status = ListFilter.Planned.malStatuses(type).first(),
                    score = 0, progress = 0, total = total, updatedAt = null, pendingSync = true,
                ),
            )
            schedulePush()
        }
    }

    fun setStatus(type: MediaType, id: Long, filter: ListFilter) = edit(type, id) {
        val s = filter.malStatuses(type).first()
        it.copy(status = s, progress = if (s == "completed" && it.total > 0) it.total else it.progress)
    }

    fun setProgress(type: MediaType, id: Long, value: Int) = edit(type, id) {
        val p = if (it.total > 0) value.coerceIn(0, it.total) else value.coerceAtLeast(0)
        val status = when {
            it.total > 0 && p >= it.total -> "completed"
            p > 0 && it.status.startsWith("plan_to") -> ListFilter.Watching.malStatuses(type).first()
            else -> it.status
        }
        it.copy(progress = p, status = status)
    }

    fun setScore(type: MediaType, id: Long, score: Int) = edit(type, id) { it.copy(score = score.coerceIn(0, 10)) }

    private fun edit(type: MediaType, id: Long, change: (EntryEntity) -> EntryEntity) {
        scope.launch {
            val changed = db.withTransaction {
                val e = db.entries().get(type.name, id) ?: return@withTransaction false
                val n = change(e)
                if (n == e) return@withTransaction false
                db.entries().update(n.copy(pendingSync = true))
                true
            }
            if (changed) schedulePush()
        }
    }

    suspend fun clearLocal() = db.entries().clear()

    private fun ListItem.toEntity(type: MediaType) = EntryEntity(
        type = type.name,
        malId = node.id,
        title = node.title,
        cover = node.picture?.medium ?: node.picture?.large,
        status = listStatus.status,
        score = listStatus.score,
        progress = (if (type == MediaType.Anime) listStatus.episodesWatched else listStatus.chaptersRead) ?: 0,
        total = (if (type == MediaType.Anime) node.numEpisodes else node.numChapters) ?: 0,
        updatedAt = listStatus.updatedAt,
    )
}
