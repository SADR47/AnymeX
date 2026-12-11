package com.anymex.app.data.auth

import android.net.Uri
import com.anymex.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.security.SecureRandom

class NotLoggedInException : IOException("Not logged in")

@Serializable
private data class TokenResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String,
    @SerialName("expires_in") val expiresIn: Long,
)

/** MyAnimeList OAuth2 with PKCE. MAL only supports the "plain" challenge method. */
class MalAuth(
    private val store: AuthStore,
    private val http: OkHttpClient,
    private val json: Json,
) {
    private val clientId = BuildConfig.MAL_CLIENT_ID
    private val refreshLock = Mutex()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    val isConfigured: Boolean get() = clientId.isNotBlank()

    /** For public, no-login requests (guests). */
    val publicClientId: String? get() = clientId.ifBlank { null }

    suspend fun loginUri(): Uri {
        _error.value = null
        val verifier = randomString(96)
        val state = randomString(24)
        store.savePkce(verifier, state)
        return Uri.parse(AUTHORIZE_URL).buildUpon()
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("client_id", clientId)
            .appendQueryParameter("code_challenge", verifier)
            .appendQueryParameter("code_challenge_method", "plain")
            .appendQueryParameter("state", state)
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .build()
    }

    /** Called with anymex://auth?code=...&state=... */
    suspend fun handleRedirect(uri: Uri): Boolean {
        val (verifier, expectedState) = store.pkce() ?: return fail("Login expired, try again")
        store.clearPkce()
        uri.getQueryParameter("error")?.let { return fail("Login cancelled") }
        val code = uri.getQueryParameter("code") ?: return fail("Login failed")
        if (uri.getQueryParameter("state") != expectedState) return fail("Login failed, try again")

        return try {
            val body = FormBody.Builder()
                .add("client_id", clientId)
                .add("grant_type", "authorization_code")
                .add("code", code)
                .add("code_verifier", verifier)
                .add("redirect_uri", REDIRECT_URI)
                .build()
            val t = postToken(body) ?: return fail("Login failed")
            store.saveTokens(t)
            _error.value = null
            true
        } catch (e: IOException) {
            fail("No connection, try again")
        }
    }

    /** A valid access token, refreshing first if it's about to expire. Null if logged out. */
    suspend fun accessToken(): String? {
        val t = store.tokens() ?: return null
        return if (System.currentTimeMillis() < t.expiresAt - 60_000) t.access else refresh(t.access)
    }

    /**
     * Refresh the token. [stale] is the token that just failed; if another caller already
     * refreshed it, the new one is returned without a second request.
     * Logs out only if MAL rejects the refresh token, not on network errors.
     */
    suspend fun refresh(stale: String?): String? = refreshLock.withLock {
        val current = store.tokens() ?: return null
        if (stale != null && current.access != stale) return current.access
        val body = FormBody.Builder()
            .add("client_id", clientId)
            .add("grant_type", "refresh_token")
            .add("refresh_token", current.refresh)
            .build()
        val t = postToken(body)
        if (t == null) {
            store.clear()
            _error.value = "Session expired, please log in again"
            return null
        }
        store.saveTokens(t)
        t.access
    }

    /** Returns tokens, null if MAL rejected the request (4xx), throws on network/server errors. */
    private suspend fun postToken(body: FormBody): Tokens? = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(TOKEN_URL).post(body).build()
        http.newCall(req).execute().use { resp ->
            if (resp.code in 400..499) return@withContext null
            if (!resp.isSuccessful) throw IOException("MAL token error ${resp.code}")
            val r = json.decodeFromString<TokenResponse>(resp.body!!.string())
            Tokens(r.accessToken, r.refreshToken, System.currentTimeMillis() + r.expiresIn * 1000)
        }
    }

    private fun fail(msg: String): Boolean {
        _error.value = msg
        return false
    }

    private fun randomString(len: Int): String {
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"
        val rnd = SecureRandom()
        return String(CharArray(len) { chars[rnd.nextInt(chars.length)] })
    }

    companion object {
        const val REDIRECT_SCHEME = "anymex"
        const val REDIRECT_URI = "anymex://auth"
        private const val AUTHORIZE_URL = "https://myanimelist.net/v1/oauth2/authorize"
        private const val TOKEN_URL = "https://myanimelist.net/v1/oauth2/token"
    }
}
