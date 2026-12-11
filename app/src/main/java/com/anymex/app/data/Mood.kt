package com.anymex.app.data

import android.content.Context
import com.anymex.app.data.local.EntryEntity
import com.anymex.app.data.remote.MalApi
import com.anymex.app.data.remote.Node
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import kotlin.random.Random

/** Each mood is a handful of MAL genres. */
enum class Mood(val label: String, val genres: Set<String>) {
    Hype("Hype", setOf("Action", "Shounen", "Sports", "Martial Arts")),
    Chill("Chill", setOf("Slice of Life", "Iyashikei", "CGDCT")),
    Laugh("Laugh", setOf("Comedy", "Parody", "Gag Humor")),
    Cry("Cry", setOf("Drama")),
    Love("Love", setOf("Romance")),
    Spooky("Spooky", setOf("Horror", "Suspense")),
    MindBending("Mind-bending", setOf("Psychological", "Mystery", "Sci-Fi")),
    Adventure("Adventure", setOf("Adventure", "Fantasy", "Isekai")),
}

enum class Length(val label: String) {
    Any("Any length"), Movie("A movie"), Short("Short (≤13 eps)"), Long("Long run");

    fun fits(n: Node): Boolean {
        val eps = n.numEpisodes ?: 0
        return when (this) {
            Any -> true
            Movie -> n.mediaType == "movie"
            Short -> n.mediaType != "movie" && eps in 1..13
            Long -> eps > 24
        }
    }
}

/**
 * The titles Mood picks from, always on the phone so suggestions are instant and work offline.
 * Order: the copy saved last time, else the starter pool built into the app; then a quiet refresh once a day.
 */
class MoodPool(
    private val context: Context,
    private val api: MalApi,
    private val cache: DiskCache,
    private val scope: CoroutineScope,
) {
    private val _pool = MutableStateFlow<List<Node>>(emptyList())
    val pool: StateFlow<List<Node>> = _pool

    /** Last mood picked; reopening the tab shows it straight away. */
    val lastMood = MutableStateFlow<Mood?>(null)
    val lastLength = MutableStateFlow(Length.Any)

    private val serializer = ListSerializer(Node.serializer())
    private var started = false

    fun start() {
        if (started) return
        started = true
        scope.launch(Dispatchers.IO) {
            val saved = cache.read(FILE, serializer)
            _pool.value = saved ?: runCatching {
                api.parsePool(context.assets.open("mood_pool.json").bufferedReader().use { it.readText() })
            }.getOrDefault(emptyList())
            if (cache.read(FILE, serializer, DAY_MS) == null) {
                val fresh = runCatching { api.moodPool() }.getOrDefault(emptyList())
                if (fresh.size > 100) {
                    _pool.value = fresh
                    cache.write(FILE, serializer, fresh)
                }
            }
        }
    }

    /** Well-rated matches you don't have yet; reshuffled per [seed] so each visit feels fresh. */
    fun suggest(mood: Mood, length: Length, mine: Set<Long>, seed: Int): List<Node> {
        val matches = _pool.value.filter { n ->
            n.id !in mine && length.fits(n) && n.genres.any { it.name in mood.genres }
        }.sortedByDescending { it.mean ?: 0.0 }
        // The best 60 in a fresh order, then the rest by score.
        val top = matches.take(60).shuffled(Random(seed))
        return (top + matches.drop(60)).take(40)
    }

    /** Planned titles that fit the mood (genres from the pool or from saved title pages). */
    fun fromPlanned(mood: Mood, length: Length, planned: List<EntryEntity>, details: (Long) -> Node?): List<EntryEntity> {
        val byId = _pool.value.associateBy { it.id }
        return planned.filter { e ->
            val n = byId[e.malId] ?: details(e.malId) ?: return@filter false
            length.fits(n) && n.genres.any { it.name in mood.genres }
        }
    }

    private companion object {
        const val FILE = "mood_pool.json"
        const val DAY_MS = 24 * 60 * 60 * 1000L
    }
}
