package com.anymex.app.data.remote

import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll

import com.anymex.app.data.MediaType
import com.anymex.app.data.auth.MalAuth
import com.anymex.app.data.auth.NotLoggedInException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException

@Serializable
data class ListPage(val data: List<ListItem> = emptyList(), val paging: Paging = Paging())

@Serializable
data class Paging(val next: String? = null)

@Serializable
data class ListItem(val node: Node, @SerialName("list_status") val listStatus: ListStatus)

@Serializable
data class Picture(val medium: String? = null, val large: String? = null)

@Serializable
data class AltTitles(val en: String? = null, val ja: String? = null)

@Serializable
data class Named(val name: String = "")

@Serializable
data class AuthorRef(val node: Person = Person())

@Serializable
data class Person(
    @SerialName("first_name") val firstName: String? = null,
    @SerialName("last_name") val lastName: String? = null,
)

/** Weekly slot in Japan time (JST), e.g. "saturday" / "23:30". */
@Serializable
data class Broadcast(
    @SerialName("day_of_the_week") val day: String? = null,
    @SerialName("start_time") val time: String? = null,
)

@Serializable
data class Season(val year: Int? = null, val season: String? = null)

/** A sequel, prequel, adaptation, ... of a title. */
@Serializable
data class Related(
    val node: Node,
    @SerialName("relation_type_formatted") val relation: String? = null,
)

@Serializable
data class Recommendation(val node: Node, @SerialName("num_recommendations") val votes: Int = 0)

/** Magazine a manga ran in. */
@Serializable
data class SerialRef(val node: Named = Named())

@Serializable
data class Node(
    val id: Long,
    val title: String,
    @SerialName("main_picture") val picture: Picture? = null,
    @SerialName("num_episodes") val numEpisodes: Int? = null,
    @SerialName("num_chapters") val numChapters: Int? = null,
    @SerialName("media_type") val mediaType: String? = null,
    @SerialName("start_season") val startSeason: Season? = null,
    @SerialName("start_date") val startDate: String? = null,
    val status: String? = null,
    val synopsis: String? = null,
    val mean: Double? = null,
    val rank: Int? = null,
    @SerialName("alternative_titles") val altTitles: AltTitles? = null,
    val genres: List<Named> = emptyList(),
    val studios: List<Named> = emptyList(),
    val authors: List<AuthorRef> = emptyList(),
    val broadcast: Broadcast? = null,
    @SerialName("end_date") val endDate: String? = null,
    val source: String? = null,
    /** Seconds per episode. */
    @SerialName("average_episode_duration") val episodeSeconds: Int? = null,
    val rating: String? = null,
    val popularity: Int? = null,
    @SerialName("num_list_users") val members: Int? = null,
    @SerialName("num_volumes") val numVolumes: Int? = null,
    val serialization: List<SerialRef> = emptyList(),
    @SerialName("related_anime") val relatedAnime: List<Related> = emptyList(),
    @SerialName("related_manga") val relatedManga: List<Related> = emptyList(),
    val recommendations: List<Recommendation> = emptyList(),
) {
    /** "saturday 23:30" (JST), or "" when unknown. */
    val broadcastKey: String
        get() = broadcast?.let { b ->
            if (b.day.isNullOrBlank() || b.time.isNullOrBlank()) "" else "${b.day} ${b.time}"
        } ?: ""

    /** Studio for anime, author(s) for manga. */
    fun creators(): String? = (studios.map { it.name }.ifEmpty {
        authors.map { listOfNotNull(it.node.firstName, it.node.lastName).filter { s -> s.isNotBlank() }.joinToString(" ") }
    }).filter { it.isNotBlank() }.take(2).joinToString(", ").ifBlank { null }

    fun total(type: MediaType): Int = (if (type == MediaType.Anime) numEpisodes else numChapters) ?: 0

    val cover: String? get() = picture?.medium ?: picture?.large

    val airing: Boolean get() = status == "currently_airing" || status == "currently_publishing"

    /** "TV · 2017 fall", "Manga · 2019" */
    fun meta(): String {
        val kind = mediaType?.let(::prettyType)
        val season = startSeason?.let { listOfNotNull(it.season?.replaceFirstChar { c -> c.uppercase() }, it.year?.toString()).joinToString(" ") }
            ?.takeIf { it.isNotBlank() }
            ?: startDate?.take(4)
        return listOfNotNull(kind, season).joinToString(" · ")
    }

    fun statusLabel(): String? = when (status) {
        "finished_airing", "finished" -> "Finished"
        "currently_airing" -> "Airing"
        "currently_publishing" -> "Publishing"
        "not_yet_aired" -> "Not yet aired"
        "not_yet_published" -> "Not yet published"
        "on_hiatus" -> "On hiatus"
        "discontinued" -> "Discontinued"
        else -> null
    }
}

fun prettyType(t: String): String? = when (t) {
    "unknown", "" -> null
    "tv" -> "TV"
    "ova", "ona", "pv", "cm" -> t.uppercase()
    "tv_special" -> "TV special"
    "light_novel" -> "Light novel"
    "one_shot" -> "One-shot"
    else -> t.replace('_', ' ').replaceFirstChar { it.uppercase() }
}

@Serializable
data class ListStatus(
    val status: String,
    val score: Int = 0,
    @SerialName("num_episodes_watched") val episodesWatched: Int? = null,
    @SerialName("num_chapters_read") val chaptersRead: Int? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
data class Me(
    val name: String,
    val picture: String? = null,
    @SerialName("joined_at") val joinedAt: String? = null,
    @SerialName("anime_statistics") val stats: AnimeStats? = null,
)

@Serializable
data class AnimeStats(
    @SerialName("num_items_completed") val completed: Int = 0,
    @SerialName("num_episodes") val episodes: Int = 0,
    @SerialName("num_days") val days: Double = 0.0,
    @SerialName("mean_score") val meanScore: Double = 0.0,
)

@Serializable
private data class SearchPage(val data: List<SearchItem> = emptyList())

@Serializable
private data class SearchItem(val node: Node)

class HttpStatusException(val code: Int) : IOException("MyAnimeList error $code")

class MalApi(
    private val http: OkHttpClient,
    private val auth: MalAuth,
    private val json: Json,
) {
    suspend fun me(): Me = json.decodeFromString(get("$BASE/users/@me?fields=anime_statistics"))

    /** Discover list: top airing anime, or most popular manga. */
    suspend fun ranking(type: MediaType): List<Node> =
        ranking(type, if (type == MediaType.Anime) "airing" else "bypopularity")

    /** A MAL ranking: all, airing, upcoming, bypopularity, favorite, manga, manhwa, ... */
    suspend fun ranking(type: MediaType, rankingType: String, limit: Int = 20): List<Node> {
        val url = BASE.toHttpUrl().newBuilder()
            .addPathSegment(type.path)
            .addPathSegment("ranking")
            .addQueryParameter("ranking_type", rankingType)
            .addQueryParameter("limit", "$limit")
            .addQueryParameter("fields", type.nodeFields)
            .build()
        return json.decodeFromString<SearchPage>(get(url.toString())).data.map { it.node }
    }

    /** This season's anime, most popular first. */
    suspend fun seasonal(year: Int, season: String, limit: Int = 20): List<Node> {
        val url = BASE.toHttpUrl().newBuilder()
            .addPathSegments("anime/season/$year/$season")
            .addQueryParameter("sort", "anime_num_list_users")
            .addQueryParameter("limit", "$limit")
            .addQueryParameter("fields", MediaType.Anime.nodeFields)
            .build()
        return json.decodeFromString<SearchPage>(get(url.toString())).data.map { it.node }
    }

    /** Another user's public anime list, most recently updated first. 404 = no such user, 403 = private. */
    suspend fun userList(user: String): List<ListItem> {
        val url = BASE.toHttpUrl().newBuilder()
            .addPathSegments("users/$user/animelist")
            .addQueryParameter("fields", "list_status," + MediaType.Anime.nodeFields)
            .addQueryParameter("sort", "list_updated_at")
            .addQueryParameter("limit", "100")
            .addQueryParameter("nsfw", "true")
            .build()
        return json.decodeFromString<ListPage>(get(url.toString())).data
    }

    /** The user's whole anime or manga list, following pagination. */
    suspend fun myList(type: MediaType): List<ListItem> {
        val path = if (type == MediaType.Anime) "animelist" else "mangalist"
        val out = mutableListOf<ListItem>()
        var url: String? = "$BASE/users/@me/$path?fields=list_status,${type.nodeFields}&limit=1000&nsfw=true"
        while (url != null) {
            val page = json.decodeFromString<ListPage>(get(url))
            out += page.data
            url = page.paging.next
        }
        return out
    }

    suspend fun search(type: MediaType, query: String): List<Node> {
        val url = BASE.toHttpUrl().newBuilder()
            .addPathSegment(type.path)
            .addQueryParameter("q", query.take(64))
            .addQueryParameter("limit", "25")
            .addQueryParameter("fields", type.nodeFields)
            .build()
        return json.decodeFromString<SearchPage>(get(url.toString())).data.map { it.node }
    }

    suspend fun details(type: MediaType, id: Long): Node {
        val url = BASE.toHttpUrl().newBuilder()
            .addPathSegment(type.path)
            .addPathSegment(id.toString())
            .addQueryParameter(
                "fields",
                "synopsis,mean,rank,popularity,num_list_users,alternative_titles,genres,end_date,related_anime,related_manga,recommendations," +
                    (if (type == MediaType.Anime) "studios,source,average_episode_duration,rating,start_date,"
                    else "authors{first_name,last_name},num_volumes,serialization{name},") + type.nodeFields,
            )
            .build()
        return json.decodeFromString(get(url.toString()))
    }

    /** Write one entry's status/progress/score to the user's MAL list. */
    suspend fun updateListStatus(type: MediaType, id: Long, status: String, progress: Int, score: Int) {
        val field = if (type == MediaType.Anime) "num_watched_episodes" else "num_chapters_read"
        val body = FormBody.Builder()
            .add("status", status)
            .add(field, progress.toString())
            .add("score", score.toString())
            .build()
        execute { it.url("$BASE/${type.path}/$id/my_list_status").patch(body) }
    }

    /** Remove from the user's MAL list. Already gone (404) counts as done. */
    suspend fun deleteListStatus(type: MediaType, id: Long) {
        try {
            execute { it.url("$BASE/${type.path}/$id/my_list_status").delete() }
        } catch (e: HttpStatusException) {
            if (e.code != 404) throw e
        }
    }

    private val MediaType.path get() = if (this == MediaType.Anime) "anime" else "manga"
    private val MediaType.nodeFields
        get() = if (this == MediaType.Anime) "num_episodes,media_type,start_season,status,broadcast"
        else "num_chapters,media_type,start_date,status"

    private suspend fun get(url: String): String = execute { it.url(url) }

    private suspend fun execute(build: (Request.Builder) -> Request.Builder): String = withContext(Dispatchers.IO) {
        // Guests have no token: public endpoints (search, details, rankings) work with the app's client ID.
        val token = auth.accessToken() ?: run {
            val id = auth.publicClientId ?: throw NotLoggedInException()
            return@withContext http.newCall(build(Request.Builder()).header("X-MAL-CLIENT-ID", id).build()).execute().use {
                if (!it.isSuccessful) throw HttpStatusException(it.code)
                it.body!!.string()
            }
        }
        var resp = call(build, token)
        if (resp.code == 401) {
            resp.close()
            val fresh = auth.refresh(token) ?: throw NotLoggedInException()
            resp = call(build, fresh)
        }
        resp.use {
            if (!it.isSuccessful) throw HttpStatusException(it.code)
            it.body!!.string()
        }
    }

    private fun call(build: (Request.Builder) -> Request.Builder, token: String): Response =
        http.newCall(build(Request.Builder()).header("Authorization", "Bearer $token").build()).execute()

    companion object {
        private const val BASE = "https://api.myanimelist.net/v2"
    }
}