package com.anymex.app.data.auth

import androidx.datastore.preferences.core.booleanPreferencesKey
import kotlinx.coroutines.flow.combine

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

data class Tokens(val access: String, val refresh: String, val expiresAt: Long)

private val Context.authStore by preferencesDataStore(name = "auth")

/** Guest profile; unlike tokens, this is included in Android backups. */
private val Context.profileStore by preferencesDataStore(name = "profile")

/** Tokens and in-flight PKCE values. Lives in app-private storage, excluded from backups. */
class AuthStore(private val context: Context) {
    private val access = stringPreferencesKey("access_token")
    private val refresh = stringPreferencesKey("refresh_token")
    private val expiresAt = longPreferencesKey("expires_at")
    private val verifier = stringPreferencesKey("pkce_verifier")
    private val state = stringPreferencesKey("pkce_state")
    private val usernameKey = stringPreferencesKey("username")

    private val data get() = context.authStore.data

    private val guestKey = booleanPreferencesKey("guest")
    private val guestNameKey = stringPreferencesKey("guest_name")

    /** Signed in with MAL, or using the app as a guest. */
    val loggedIn: Flow<Boolean> = combine(data, context.profileStore.data) { a, p -> a[refresh] != null || p[guestKey] == true }

    /** Using the app without an account: list kept on the phone only. */
    val isGuest: Flow<Boolean> = combine(data, context.profileStore.data) { a, p -> a[refresh] == null && p[guestKey] == true }
    val guestName: Flow<String> = context.profileStore.data.map { it[guestNameKey] ?: "You" }

    suspend fun startGuest(name: String = "You") = context.profileStore.edit {
        it[guestKey] = true
        it[guestNameKey] = name
    }

    suspend fun setGuestName(name: String) = context.profileStore.edit { it[guestNameKey] = name.trim().ifBlank { "You" } }

    private val guestPictureKey = stringPreferencesKey("guest_picture")

    /** The guest's own picture (a copy kept in the app's files), or null. */
    val guestPicture: Flow<String?> = context.profileStore.data.map { it[guestPictureKey] }

    suspend fun setGuestPicture(uri: String?) = context.profileStore.edit {
        if (uri == null) it.remove(guestPictureKey) else it[guestPictureKey] = uri
    }

    /** Copies a picked photo into the app's own files so it survives the gallery item being deleted. */
    suspend fun savePicture(picked: android.net.Uri): String? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val dir = java.io.File(context.filesDir, "profile").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val out = java.io.File(dir, "picture-${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(picked)!!.use { input -> out.outputStream().use { input.copyTo(it) } }
            android.net.Uri.fromFile(out).toString()
        }.getOrNull()
    }
    val username: Flow<String?> = data.map { it[usernameKey] }

    suspend fun tokens(): Tokens? = data.first().toTokens()

    private fun Preferences.toTokens(): Tokens? {
        val a = this[access] ?: return null
        val r = this[refresh] ?: return null
        return Tokens(a, r, this[expiresAt] ?: 0L)
    }

    suspend fun saveTokens(t: Tokens) = context.authStore.edit {
        it[access] = t.access
        it[refresh] = t.refresh
        it[expiresAt] = t.expiresAt
    }

    suspend fun savePkce(v: String, s: String) = context.authStore.edit {
        it[verifier] = v
        it[state] = s
    }

    suspend fun pkce(): Pair<String, String>? {
        val p = data.first()
        return (p[verifier] ?: return null) to (p[state] ?: return null)
    }

    suspend fun clearPkce() = context.authStore.edit {
        it.remove(verifier)
        it.remove(state)
    }

    suspend fun saveUsername(name: String) = context.authStore.edit { it[usernameKey] = name }

    suspend fun clear() {
        context.authStore.edit { it.clear() }
        context.profileStore.edit { it.clear() }
    }
}
