package com.anymex.app.data.auth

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

/** Tokens and in-flight PKCE values. Lives in app-private storage, excluded from backups. */
class AuthStore(private val context: Context) {
    private val access = stringPreferencesKey("access_token")
    private val refresh = stringPreferencesKey("refresh_token")
    private val expiresAt = longPreferencesKey("expires_at")
    private val verifier = stringPreferencesKey("pkce_verifier")
    private val state = stringPreferencesKey("pkce_state")
    private val usernameKey = stringPreferencesKey("username")

    private val data get() = context.authStore.data

    val loggedIn: Flow<Boolean> = data.map { it[refresh] != null }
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

    suspend fun clear() = context.authStore.edit { it.clear() }
}
