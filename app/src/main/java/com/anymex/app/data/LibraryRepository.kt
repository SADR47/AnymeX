package com.anymex.app.data

import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.serialization.json.Json
import java.time.LocalDate

import androidx.room.withTransaction
import com.anymex.app.data.auth.AuthStore
import com.anymex.app.data.auth.NotLoggedInException
import com.anymex.app.data.local.AppDatabase
import com.anymex.app.data.local.EntryEntity
import com.anymex.app.data.local.STATUS_REMOVED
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

private const val SHELF_AGE_MS = 6 * 60 * 60 * 1000L

private fun spec(title: String, load: suspend () -> List<Node>): Pair<String, suspend () -> List<Node>> = title to load

class LibraryRepository(
    private val db: AppDatabase,
    private val api: MalApi,
    private val authStore: AuthStore,
    private val scope: CoroutineScope,
    private val cache: DiskCache,
    private val json: Json,
    private val schedulePush: () -> Unit,
) {
    private val dao get() = db.entries()
    /** Every entry on both lists. */
    fun all(): Flow<List<EntryEntity>> = dao.observeAll()

    /** Same as [all], kept warm so screens never start empty when they come back. */
    val allState: StateFlow<List<EntryEntity>?> by lazy { dao.observeAll().stateIn(scope, SharingStarted.Eagerly, null) }

    private suspend fun guest(): Boolean = authStore.isGuest.first()

    /** Someone else's public MAL anime list. */
    suspend fun userList(user: String): List<ListItem> = api.userList(user)

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing

    private val _hasSynced = MutableStateFlow(false)
    val hasSynced: StateFlow<Boolean> = _hasSynced

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _lastSynced = MutableStateFlow<Long?>(null)
    /** When the last successful sync finished (epoch millis), or null. */
    val lastSynced: StateFlow<Long?> = _lastSynced

    /** Watching is sorted by most recently updated, like MAL; other tabs by title. */
    fun entries(type: MediaType, filter: ListFilter): Flow<List<EntryEntity>> =
        dao.observe(type.name, listOf(filter.malStatus(type))).map { list ->
            if (filter == ListFilter.Watching) list.sortedByDescending { it.updatedAt.orEmpty() } else list
        }

    private val entryStates = ConcurrentHashMap<String, StateFlow<List<EntryEntity>?>>()

    /** [entries], kept warm: switching tabs or pages shows the last list at once instead of a blank. */
    fun entriesState(type: MediaType, filter: ListFilter): StateFlow<List<EntryEntity>?> =
        entryStates.getOrPut("${type.name}-${filter.name}") { entries(type, filter).stateIn(scope, SharingStarted.Eagerly, null) }

    /** Every status at once (the All page), most recently updated first; kept warm like [entriesState]. */
    fun allEntriesState(type: MediaType): StateFlow<List<EntryEntity>?> =
        entryStates.getOrPut("${type.name}-All") {
            dao.observe(type.name, ListFilter.entries.map { it.malStatus(type) })
                .map { list -> list.sortedByDescending { it.updatedAt.orEmpty() } }
                .stateIn(scope, SharingStarted.Eagerly, null)
        }

    fun entry(type: MediaType, id: Long): Flow<EntryEntity?> = dao.observeOne(type.name, id)

    fun idsInList(type: MediaType): Flow<Set<Long>> = dao.observeIds(type.name).map { it.toSet() }

    suspend fun search(type: MediaType, query: String): List<Node> = api.search(type, query)

    private val detailMem = ConcurrentHashMap<String, Node>()

    /** Details already in memory (instant), or null. */
    fun cachedDetails(type: MediaType, id: Long): Node? = detailMem["${type.name}-$id"]

    /** Details saved on the phone from an earlier visit, or null. */
    suspend fun storedDetails(type: MediaType, id: Long): Node? = withContext(Dispatchers.IO) {
        cache.read("d-${type.name}-$id.json", Node.serializer())?.also { detailMem["${type.name}-$id"] = it }
    }

    /** Loads a picture into the image cache ahead of time (set by the app; no-op in tests). */
    var preloadImage: (String) -> Unit = {}

    /** On mobile data right now (set by the app). */
    var isMetered: () -> Boolean = { false }

    /** Whether downloading the whole list ahead is allowed now: the Download ahead setting, Wi-Fi, Data Saver (set by the app). */
    var mayDownloadAhead: suspend () -> Boolean = { true }

    private var warming: kotlinx.coroutines.Job? = null

    /**
     * Quietly saves details and big covers for everything in your list, a few at a time, so opening any of
     * them is instant (and works offline). Titles already saved are skipped, so after the first run it only
     * fetches what's new.
     */
    fun warmDetails() {
        if (warming?.isActive == true) return
        warming = scope.launch(Dispatchers.IO) {
            // Careful with mobile data: by default this only runs on Wi-Fi.
            if (!mayDownloadAhead()) return@launch
            val entries = dao.observeAll().first().filter { it.status != STATUS_REMOVED }
                // What you're watching first: those are the pages you open most.
                .sortedBy { if (it.status == "watching" || it.status == "reading") 0 else 1 }
            for (e in entries) {
                val type = runCatching { MediaType.valueOf(e.type) }.getOrNull() ?: continue
                val saved = storedDetails(type, e.malId)
                val node = saved ?: runCatching { details(type, e.malId) }.getOrNull()
                e.cover?.let(preloadImage)
                node?.picture?.large?.let(preloadImage)
                if (saved == null) kotlinx.coroutines.delay(350) // gentle on MyAnimeList
                // Stop if the phone moved off Wi-Fi (or the setting changed) part way through.
                if (!mayDownloadAhead()) break
            }
        }
    }

    /** Opens fast: called the moment a title is tapped, so loading starts before the page shows. */
    fun prefetch(type: MediaType, id: Long) {
        if (cachedDetails(type, id) != null) return
        scope.launch { runCatching { details(type, id) } }
    }

    suspend fun details(type: MediaType, id: Long): Node = api.details(type, id).also { n ->
        detailMem["${type.name}-$id"] = n
        withContext(Dispatchers.IO) { cache.write("d-${type.name}-$id.json", Node.serializer(), n) }
    }

    private val rankingCache = mutableMapOf<MediaType, List<Node>>()
    suspend fun discover(type: MediaType): List<Node> =
        rankingCache[type] ?: api.ranking(type).also { rankingCache[type] = it }

    private val shelfMem = ConcurrentHashMap<MediaType, List<Shelf>>()

    /** Discover shelves already loaded (memory, or the last copy saved on the phone however old), or null. */
    suspend fun cachedShelves(type: MediaType): List<Shelf>? = shelfMem[type] ?: withContext(Dispatchers.IO) {
        cache.read("shelves-${type.name}.json", ShelvesSerializer)?.also { shelfMem[type] = it }
    }

    /** Whether saved shelves should be refreshed: after an hour on Wi-Fi, after [SHELF_AGE_MS] on mobile data. */
    suspend fun shelvesStale(type: MediaType): Boolean = withContext(Dispatchers.IO) {
        val age = cache.ageMs("shelves-${type.name}.json") ?: return@withContext true
        age > if (isMetered()) SHELF_AGE_MS else 60 * 60 * 1000L
    }

    fun cacheBytes(): Long = cache.sizeBytes()

    /** Discover shelves from MAL rankings; cached for a few hours. Shelves that fail are left out. */
    suspend fun shelves(type: MediaType): List<Shelf> = coroutineScope {
        val specs: List<Pair<String, suspend () -> List<Node>>> = if (type == MediaType.Anime) {
            val now = LocalDate.now()
            val season = when (now.monthValue) { in 1..3 -> "winter"; in 4..6 -> "spring"; in 7..9 -> "summer"; else -> "fall" }
            listOf(
                spec("Trending now") { api.ranking(type, "airing", 15) },
                spec("This season") { api.seasonal(now.year, season, 30) },
                spec("Top airing") { api.ranking(type, "airing", 30) },
                spec("Upcoming") { api.ranking(type, "upcoming", 30) },
                spec("Most popular") { api.ranking(type, "bypopularity", 30) },
                spec("All-time top") { api.ranking(type, "all", 30) },
            )
        } else {
            listOf(
                spec("Trending now") { api.ranking(type, "bypopularity", 15) },
                spec("Top manga") { api.ranking(type, "manga", 30) },
                spec("Top manhwa") { api.ranking(type, "manhwa", 30) },
                spec("Most popular") { api.ranking(type, "bypopularity", 30) },
                spec("Fan favourites") { api.ranking(type, "favorite", 30) },
            )
        }
        val shelves = specs.map { (title, load) -> async { runCatching { Shelf(title, load()) }.getOrNull() } }
            .awaitAll().filterNotNull().filter { it.items.isNotEmpty() }
        if (shelves.isEmpty()) throw IOException("No shelves")
        shelfMem[type] = shelves
        withContext(Dispatchers.IO) { cache.write("shelves-${type.name}.json", ShelvesSerializer, shelves) }
        shelves
    }

    /** Clear cached title data and Discover; the list and login stay. */
    fun clearCache() {
        detailMem.clear()
        shelfMem.clear()
        rankingCache.clear()
        cache.clear()
    }

    /** The whole list as a backup file (JSON). */
    suspend fun exportBackup(): String {
        val rows = dao.observeAll().first().filter { it.status != STATUS_REMOVED }
        return json.encodeToString(BackupFile.serializer(), BackupFile(entries = rows.map { it.toBackup() }))
    }

    /** Restore a backup file; returns how many titles were added or updated. */
    suspend fun importBackup(text: String): Int {
        val file = json.decodeFromString(BackupFile.serializer(), text)
        db.withTransaction { file.entries.forEach { dao.upsert(it.toEntity()) } }
        schedulePush()
        return file.entries.size
    }

    private var profileCache: Me? = null
    fun cachedProfile(): Me? = profileCache
    suspend fun profile(): Me = api.me().also { profileCache = it }

    /** Pull both lists from MAL into Room. Overlapping calls are ignored. */
    fun sync() {
        if (_syncing.value) return
        _syncing.value = true
        schedulePush()
        scope.launch {
            if (guest()) {
                // Guest lists live on the phone only; nothing to pull.
                _syncing.value = false
                _hasSynced.value = true
                warmDetails()
                return@launch
            }
            try {
                _error.value = null
                // Push local edits first so the pull below doesn't bring back older values.
                try { pushPending() } catch (_: IOException) { }
                runCatching { api.me().name }.getOrNull()?.let { authStore.saveUsername(it) }
                for (type in MediaType.entries) {
                    val items = api.myList(type).map { it.toEntity(type) }
                    dao.replaceFromRemote(type.name, items)
                }
                _lastSynced.value = System.currentTimeMillis()
                warmDetails()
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
        if (before != null) schedulePush()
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
                true
            }
            if (changed) schedulePush()
        }
    }

    /** Push every pending edit. Throws IOException on network trouble so the worker retries. */
    suspend fun pushPending() {
        if (guest()) return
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
