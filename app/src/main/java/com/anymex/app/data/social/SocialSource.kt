package com.anymex.app.data.social

import com.anymex.app.data.MediaType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf

data class Person(val id: String, val name: String, val avatarUrl: String? = null)

/** A title a friend is in the middle of. [malId] is a real MAL id so the title page opens. */
data class FriendWatching(
    val friend: Person,
    val type: MediaType,
    val malId: Long,
    val title: String,
    val cover: String? = null,
    val progress: String,
)

data class Activity(val friend: Person, val text: String, val ago: String)

/**
 * Everything the Friends tab needs. [SampleSocialSource] fills it until the backend exists;
 * a Supabase implementation drops in behind the same interface.
 */
interface SocialSource {
    fun watching(): Flow<List<FriendWatching>>
    fun activity(): Flow<List<Activity>>
    suspend fun searchPeople(query: String): List<Person>
    /** Ids of people the user has asked to follow. */
    val requested: StateFlow<Set<String>>
    suspend fun requestFriend(person: Person)
}

class SampleSocialSource : SocialSource {
    private val riku = Person("riku", "Riku")
    private val mei = Person("mei", "Mei")
    private val sora = Person("sora", "Sora")
    private val kenji = Person("kenji", "Kenji")
    private val strangers = listOf(
        Person("aki", "Aki"), Person("hana", "Hana"), Person("yuto", "Yuto"),
        Person("nami", "Nami"), Person("ren", "Ren"),
    )

    override fun watching(): Flow<List<FriendWatching>> = flowOf(
        listOf(
            FriendWatching(riku, MediaType.Anime, 52991, "Frieren", progress = "Ep 18/28"),
            FriendWatching(mei, MediaType.Anime, 57334, "Dandadan", progress = "Ep 9/12"),
            FriendWatching(sora, MediaType.Anime, 52299, "Solo Leveling", progress = "Ep 5/12"),
            FriendWatching(kenji, MediaType.Anime, 40748, "Jujutsu Kaisen", progress = "Ep 21/24"),
            FriendWatching(mei, MediaType.Anime, 52588, "Kaiju No. 8", progress = "Ep 3/12"),
        ),
    )

    override fun activity(): Flow<List<Activity>> = flowOf(
        listOf(
            Activity(riku, "finished Dandadan · rated 9", "2h"),
            Activity(mei, "started Kaiju No. 8", "5h"),
            Activity(sora, "is on Ep 5 of Solo Leveling", "yesterday"),
            Activity(kenji, "added Frieren to plan to watch", "2d"),
        ),
    )

    override suspend fun searchPeople(query: String): List<Person> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        return strangers.filter { it.name.contains(q, ignoreCase = true) }
    }

    override val requested = MutableStateFlow<Set<String>>(emptySet())

    override suspend fun requestFriend(person: Person) {
        requested.value = requested.value + person.id
    }
}
