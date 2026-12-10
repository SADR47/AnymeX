package com.anymex.app.data.social

import android.content.SharedPreferences
import com.anymex.app.data.MediaType
import com.anymex.app.data.remote.ListItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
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
 * Everything the Friends tab needs. [SampleSocialSource] fills it until the backend exists;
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

class SampleSocialSource(
    private val prefs: SharedPreferences,
    private val malList: suspend (String) -> List<ListItem>,
) : SocialSource {
    private val riku = Person("riku", "Riku")
    private val mei = Person("mei", "Mei")
    private val sora = Person("sora", "Sora")
    private val kenji = Person("kenji", "Kenji")
    private val samples = listOf(riku, mei, sora, kenji)
    private val strangers = listOf(
        Person("aki", "Aki"), Person("hana", "Hana"), Person("yuto", "Yuto"),
        Person("nami", "Nami"), Person("ren", "Ren"),
    )

    private val follows = MutableStateFlow(prefs.getStringSet(KEY_FOLLOWS, emptySet()).orEmpty().toSet())
    private val sent = MutableStateFlow<List<Activity>>(emptyList())

    private fun malPerson(name: String) = Person("mal:$name", name, malName = name)

    override fun friends(): Flow<List<Person>> =
        follows.map { names -> names.sortedBy { it.lowercase() }.map(::malPerson) + samples }

    override fun watching(): Flow<List<FriendWatching>> = flowOf(watchingSample())

    private val sampleActivity = listOf(
        Activity("a1", riku, "finished Dandadan · rated 9", "2h"),
        Activity("a2", mei, "earned the Marathoner badge", "4h"),
        Activity("a3", mei, "started Kaiju No. 8", "5h"),
        Activity("a4", sora, "is on Ep 5 of Solo Leveling", "yesterday"),
        Activity("a5", kenji, "added Frieren to plan to watch", "2d"),
    )

    override fun activity(): Flow<List<Activity>> = sent.map { it + sampleActivity }

    override suspend fun searchPeople(query: String): List<Person> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        return strangers.filter { it.name.contains(q, ignoreCase = true) }
    }

    override val requested = MutableStateFlow<Set<String>>(emptySet())
    override suspend fun requestFriend(person: Person) {
        requested.value = requested.value + person.id
    }

    override val hearted = MutableStateFlow<Set<String>>(emptySet())
    override fun toggleHeart(activityId: String) {
        val h = hearted.value
        hearted.value = if (activityId in h) h - activityId else h + activityId
    }

    override suspend fun recommend(to: Person, title: String) {
        val me = Person("me", "You")
        sent.value = listOf(Activity("r${System.currentTimeMillis()}", me, "recommended $title to ${to.name}", "now")) + sent.value
    }

    override suspend fun followMal(username: String): Person {
        val name = username.trim()
        malList(name) // throws for unknown or private users
        follows.value = follows.value + name
        prefs.edit().putStringSet(KEY_FOLLOWS, follows.value).apply()
        return malPerson(name)
    }

    override fun unfollow(person: Person) {
        val name = person.malName ?: return
        follows.value = follows.value - name
        prefs.edit().putStringSet(KEY_FOLLOWS, follows.value).apply()
    }

    override suspend fun shelf(person: Person): Shelf {
        val mal = person.malName
        if (mal != null) {
            val list = malList(mal)
            fun ListItem.item(line: String) = ShelfItem(MediaType.Anime, node.id, node.title, node.cover, line)
            val watching = list.filter { it.listStatus.status == "watching" }.map {
                val total = it.node.numEpisodes ?: 0
                val ep = it.listStatus.episodesWatched ?: 0
                it.item(if (total > 0) "Ep $ep/$total" else "Ep $ep")
            }
            val top = list.filter { it.listStatus.status == "completed" && it.listStatus.score > 0 }
                .sortedByDescending { it.listStatus.score }.take(10).map { it.item("★ ${it.listStatus.score}") }
            val recent = list.take(5).map {
                val s = it.listStatus
                when (s.status) {
                    "completed" -> "Finished ${it.node.title}" + if (s.score > 0) " · rated ${s.score}" else ""
                    "watching" -> "Watching ${it.node.title} · Ep ${s.episodesWatched ?: 0}"
                    "plan_to_watch" -> "Plans to watch ${it.node.title}"
                    "dropped" -> "Dropped ${it.node.title}"
                    else -> "Updated ${it.node.title}"
                }
            }
            return Shelf(watching, top, recent)
        }
        val mine = watchingSample().filter { it.friend.id == person.id }
            .map { ShelfItem(it.type, it.malId, it.title, it.cover, it.progress) }
        val top = listOf(
            ShelfItem(MediaType.Anime, 5114, "Fullmetal Alchemist: Brotherhood", null, "★ 10"),
            ShelfItem(MediaType.Anime, 9253, "Steins;Gate", null, "★ 10"),
            ShelfItem(MediaType.Anime, 11061, "Hunter x Hunter", null, "★ 9"),
        )
        val recent = sampleActivity.filter { it.friend.id == person.id }.map { it.text.replaceFirstChar(Char::uppercase) }
        return Shelf(mine, top, recent)
    }

    private fun watchingSample() = listOf(
        FriendWatching(riku, MediaType.Anime, 52991, "Frieren", progress = "Ep 18/28"),
        FriendWatching(mei, MediaType.Anime, 57334, "Dandadan", progress = "Ep 9/12"),
        FriendWatching(sora, MediaType.Anime, 52299, "Solo Leveling", progress = "Ep 5/12"),
        FriendWatching(kenji, MediaType.Anime, 40748, "Jujutsu Kaisen", progress = "Ep 21/24"),
        FriendWatching(mei, MediaType.Anime, 52588, "Kaiju No. 8", progress = "Ep 3/12"),
    )

    private companion object {
        const val KEY_FOLLOWS = "mal_follows"
    }
}
