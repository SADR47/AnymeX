package com.anymex.app

import android.app.Application
import com.anymex.app.data.LibraryRepository
import com.anymex.app.data.NetworkMonitor
import com.anymex.app.data.PushWorker
import com.anymex.app.data.SettingsRepository
import com.anymex.app.data.auth.AuthStore
import com.anymex.app.data.auth.MalAuth
import com.anymex.app.data.local.AppDatabase
import com.anymex.app.data.remote.MalApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AnymeXApp : Application(), coil.ImageLoaderFactory {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    private val http by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    val settings by lazy { SettingsRepository(this) }
    val authStore by lazy { AuthStore(this) }
    val auth by lazy { MalAuth(authStore, http, json) }
    private val api by lazy { MalApi(http, auth, json) }
    private val db by lazy { AppDatabase.create(this) }
    val network by lazy { NetworkMonitor(this) }
    val library by lazy {
        LibraryRepository(db, api, authStore, scope, com.anymex.app.data.DiskCache(java.io.File(cacheDir, "data"), json), json) {
            PushWorker.enqueue(this)
        }.also { repo ->
            repo.preloadImage = { url ->
                coil.Coil.imageLoader(this).enqueue(coil.request.ImageRequest.Builder(this).data(url).build())
            }
            repo.isMetered = { network.metered() }
            repo.mayDownloadAhead = {
                when (settings.downloadAhead.first()) {
                    com.anymex.app.data.DownloadAhead.Off -> false
                    com.anymex.app.data.DownloadAhead.Always -> !network.dataSaver()
                    com.anymex.app.data.DownloadAhead.WifiOnly -> !network.metered() && !network.dataSaver()
                }
            }
        }
    }

    /** Friends data: real MAL follows only, until the backend exists. */
    val social: com.anymex.app.data.social.SocialSource by lazy {
        com.anymex.app.data.social.MalSocialSource(getSharedPreferences("social", MODE_PRIVATE)) { library.userList(it) }
    }

    /** Which side (anime or manga) the user is on; shared by My list and Search. */
    val currentType = kotlinx.coroutines.flow.MutableStateFlow<com.anymex.app.data.MediaType?>(null)

    /** "Moved to Completed · Undo" messages; shown by the nav host above every page. */
    val undo = kotlinx.coroutines.flow.MutableSharedFlow<UndoEvent>(extraBufferCapacity = 4)

    /** Set by You (status bar tap): Library jumps to this status, then clears it. */
    val libraryFilter = kotlinx.coroutines.flow.MutableStateFlow<com.anymex.app.data.ListFilter?>(null)

    /**
     * Images: up to 250 MB of covers kept on the phone, so anything seen once loads instantly (and offline).
     * On mobile data, MyAnimeList covers load in their smaller size (about half the data).
     */
    override fun newImageLoader(): coil.ImageLoader = coil.ImageLoader.Builder(this)
        .diskCache {
            coil.disk.DiskCache.Builder()
                .directory(cacheDir.resolve("image_cache"))
                .maxSizeBytes(250L * 1024 * 1024)
                .build()
        }
        .components {
            add(object : coil.intercept.Interceptor {
                @OptIn(coil.annotation.ExperimentalCoilApi::class)
                override suspend fun intercept(chain: coil.intercept.Interceptor.Chain): coil.request.ImageResult {
                    val data = chain.request.data
                    // A large cover already saved on the phone is used as is; only new ones come in small.
                    if (data is String && network.metered() && data.contains("cdn.myanimelist.net") && data.endsWith("l.jpg") &&
                        coil.Coil.imageLoader(this@AnymeXApp).diskCache?.get(data)?.also { it.close() } == null
                    ) {
                        return chain.proceed(chain.request.newBuilder().data(data.removeSuffix("l.jpg") + ".jpg").build())
                    }
                    return chain.proceed(chain.request)
                }
            })
        }
        .crossfade(true)
        .build()

    suspend fun logout() {
        authStore.clear()
        library.clearLocal()
        library.clearCache()
    }
}

/** A change the user can take back for a few seconds. */
class UndoEvent(val message: String, val undo: () -> Unit)
