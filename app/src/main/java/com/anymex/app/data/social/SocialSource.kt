package com.anymex.app.data.social

import android.content.SharedPreferences
import com.anymex.app.data.MediaType
import com.anymex.app.data.remote.ListItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map

/** A friend. [malName] is set for people followed by MyAnimeList username (real data). */
data class Person(val id: String, val name: String, val avatarUrl: String? = null, val malName: String? = null)

/** A title a friend is in the middle of. [malId] is a real MAL id so the title page opens. */
data class FriendWatching(
    val friend: Person,
    val type: MediaType,
    val malId: Long,
    val title: String,
    val cover: String? = null,
    val progress: String,
)

data class Activity(val id: String, val friend: Person, val text: String, val ago: String)

data class ShelfItem(val type: MediaType, val malId: Long, val title: String, val cover: String?, val line: String)

/** What a friend's page shows. */
data class Shelf(val watching: List<ShelfItem>, val topRated: List<ShelfItem>, val recent: List<String>)

/**
 * Everything the Friends tab needs. [MalSocialSource] fills it from MyAnimeList until the backend exists;
 * a Supabase implementation drops in behind the same interface.
 */
interface SocialSource {
    fun friends(): Flow<List<Person>>
    fun watching(): Flow<List<FriendWatching>>
    fun activity(): Flow<List<Activity>>
    suspend fun searchPeople(query: String): List<Person>

    /** Ids of people the user has asked to add. */
    val requested: StateFlow<Set<String>>
    suspend fun requestFriend(person: Person)

    /** Activity ids the user has hearted. */
    val hearted: StateFlow<Set<String>>
    fun toggleHeart(activityId: String)

    suspend fun recommend(to: Person, title: String)

    /** Follow someone by MyAnimeList username. Throws if the user doesn't exist or the list is private. */
    suspend fun followMal(username: String): Person
    fun unfollow(person: Person)

    suspend fun shelf(person: Person): Shelf
}

private val MAL_NAME = Regex("^[A-Za-z0-9_-]{2,16}$")
fun isMalUsername(s: String) = MAL_NAME.matches(s.trim())

/**
 * Real data only: people the user follows by MyAnimeList username, and what their public MAL lists show.
 * No made-up people. Friend requests, hearts and recommendations need the backend, so they do nothing yet.
 */
class MalSocialSource(
    private val prefs: SharedPreferences,
    private val malList: suspend (String) -> List<ListItem>,
) : SocialSource {
    private val follows = MutableStateFlow(prefs.getStringSet(KEY_FOLLOWS, emptySet()).orEmpty().toSet())
    private val cache = mutableMapOf<String, List<ListItem>>()

    private fun malPerson(name: String) = Person("mal:$name", name, malName = name)

    private suspend fun listFor(name: String): List<ListItem> =
        cache[name] ?: malList(name).also { cache[name] = it }

    /** Every followed person's list, newest update first; people whose list fails to load are skipped. */
    private suspend fun lists(names: Set<String>): List<Pair<Person, ListItem>> =
        names.flatMap { name ->
            val p = malPerson(name)
            runCatching { listFor(name) }.getOrDefault(emptyList()).map { p to it }
        }.sortedByDescending { it.second.listStatus.updatedAt.orEmpty() }

    override fun friends(): Flow<List<Person>> =
        follows.map { names -> names.sortedBy { it.lowercase() }.map(::malPerson) }

    override fun watching(): Flow<List<FriendWatching>> = follows.map { names ->
        lists(names).filter { it.second.listStatus.status == "watching" }.take(20).map { (p, item) ->
            val total = item.node.numEpisodes ?: 0
            val ep = item.listStatus.episodesWatched ?: 0
            FriendWatching(p, MediaType.Anime, item.node.id, item.node.title, item.node.cover, if (total > 0) "Ep $ep/$total" else "Ep $ep")
        }
    }

    override fun activity(): Flow<List<Activity>> = follows.map { names ->
        val now = System.currentTimeMillis()
        lists(names).take(30).map { (p, item) ->
            Activity("${p.id}:${item.node.id}", p, line(item).replaceFirstChar(Char::lowercase), ago(item.listStatus.updatedAt, now))
        }
    }

    override suspend fun searchPeople(query: String): List<Person> = emptyList()

    override val requested = MutableStateFlow<Set<String>>(emptySet())
    override suspend fun requestFriend(person: Person) = Unit

    override val hearted = MutableStateFlow<Set<String>>(emptySet())
    override fun toggleHeart(activityId: String) = Unit

    override suspend fun recommend(to: Person, title: String) = Unit

    override suspend fun followMal(username: String): Person {
        val name = username.trim()
        cache[name] = malList(name) // throws for unknown or private users
        follows.value = follows.value + name
        prefs.edit().putStringSet(KEY_FOLLOWS, follows.value).apply()
        return malPerson(name)
    }

    override fun unfollow(person: Person) {
        val name = person.malName ?: return
        follows.value = follows.value - name
        cache.remove(name)
        prefs.edit().putStringSet(KEY_FOLLOWS, follows.value).apply()
    }

    override suspend fun shelf(person: Person): Shelf {
        val mal = person.malName ?: return Shelf(emptyList(), emptyList(), emptyList())
        val list = listFor(mal)
        fun ListItem.item(line: String) = ShelfItem(MediaType.Anime, node.id, node.title, node.cover, line)
        val watching = list.filter { it.listStatus.status == "watching" }.map {
            val total = it.node.numEpisodes ?: 0
            val ep = it.listStatus.episodesWatched ?: 0
            it.item(if (total > 0) "Ep $ep/$total" else "Ep $ep")
        }
        val top = list.filter { it.listStatus.status == "completed" && it.listStatus.score > 0 }
            .sortedByDescending { it.listStatus.score }.take(10).map { it.item("★ ${it.listStatus.score}") }
        val recent = list.sortedByDescending { it.listStatus.updatedAt.orEmpty() }.take(5).map(::line)
        return Shelf(watching, top, recent)
    }

    private fun line(it: ListItem): String {
        val s = it.listStatus
        return when (s.status) {
            "completed" -> "Finished ${it.node.title}" + if (s.score > 0) " · rated ${s.score}" else ""
            "watching" -> "Watching ${it.node.title} · Ep ${s.episodesWatched ?: 0}"
            "plan_to_watch" -> "Plans to watch ${it.node.title}"
            "dropped" -> "Dropped ${it.node.title}"
            "on_hold" -> "Paused ${it.node.title}"
            else -> "Updated ${it.node.title}"
        }
    }

    private fun ago(iso: String?, now: Long): String {
        val then = iso?.let { runCatching { java.time.OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull() }
            ?: return ""
        val mins = (now - then) / 60_000
        return when {
            mins < 60 -> "${mins.coerceAtLeast(1)}m"
            mins < 24 * 60 -> "${mins / 60}h"
            mins < 7 * 24 * 60 -> "${mins / (24 * 60)}d"
            else -> "${mins / (7 * 24 * 60)}w"
        }
    }

    private companion object {
        const val KEY_FOLLOWS = "mal_follows"
    }
}
