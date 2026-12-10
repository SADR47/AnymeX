package com.anymex.app.data.remote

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
data class Node(
    val id: Long,
    val title: String,
    @SerialName("main_picture") val picture: Picture? = null,
    @SerialName("num_episodes") val numEpisodes: Int? = null,
    @SerialName("num_chapters") val numChapters: Int? = null,
)

@Serializable
data class Picture(val medium: String? = null, val large: String? = null)

@Serializable
data class ListStatus(
    val status: String,
    val score: Int = 0,
    @SerialName("num_episodes_watched") val episodesWatched: Int? = null,
    @SerialName("num_chapters_read") val chaptersRead: Int? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
data class Me(val name: String)

@Serializable
data class SearchPage(val data: List<SearchItem> = emptyList())

@Serializable
data class SearchItem(val node: Node)

@Serializable
data class Details(
    val id: Long,
    val title: String,
    @SerialName("main_picture") val picture: Picture? = null,
    val synopsis: String? = null,
    @SerialName("num_episodes") val numEpisodes: Int? = null,
    @SerialName("num_chapters") val numChapters: Int? = null,
) {
    fun total(type: MediaType): Int = (if (type == MediaType.Anime) numEpisodes else numChapters) ?: 0
}

class MalApi(
    private val http: OkHttpClient,
    private val auth: MalAuth,
    private val json: Json,
) {
    suspend fun me(): Me = json.decodeFromString(get("$BASE/users/@me"))

    /** The user's whole anime or manga list, following pagination. */
    suspend fun myList(type: MediaType): List<ListItem> {
        val (path, count) = when (type) {
            MediaType.Anime -> "animelist" to "num_episodes"
            MediaType.Manga -> "mangalist" to "num_chapters"
        }
        val out = mutableListOf<ListItem>()
        var url: String? = "$BASE/users/@me/$path?fields=list_status,$count&limit=1000&nsfw=true"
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
            .addQueryParameter("fields", type.countField)
            .build()
        return json.decodeFromString<SearchPage>(get(url.toString())).data.map { it.node }
    }

    suspend fun details(type: MediaType, id: Long): Details {
        val url = BASE.toHttpUrl().newBuilder()
            .addPathSegment(type.path)
            .addPathSegment(id.toString())
            .addQueryParameter("fields", "synopsis,${type.countField}")
            .build()
        return json.decodeFromString(get(url.toString()))
    }

    private val MediaType.path get() = if (this == MediaType.Anime) "anime" else "manga"
    private val MediaType.countField get() = if (this == MediaType.Anime) "num_episodes" else "num_chapters"

    /** Write one entry's status/progress/score to the user's MAL list. */
    suspend fun updateListStatus(type: MediaType, id: Long, status: String, progress: Int, score: Int) {
        val (path, field) = when (type) {
            MediaType.Anime -> "anime" to "num_watched_episodes"
            MediaType.Manga -> "manga" to "num_chapters_read"
        }
        val body = FormBody.Builder()
            .add("status", status)
            .add(field, progress.toString())
            .add("score", score.toString())
            .build()
        execute { it.url("$BASE/$path/$id/my_list_status").patch(body) }
    }

    private suspend fun get(url: String): String = execute { it.url(url) }

    private suspend fun execute(build: (Request.Builder) -> Request.Builder): String = withContext(Dispatchers.IO) {
        val token = auth.accessToken() ?: throw NotLoggedInException()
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

class HttpStatusException(val code: Int) : IOException("MyAnimeList error $code")
