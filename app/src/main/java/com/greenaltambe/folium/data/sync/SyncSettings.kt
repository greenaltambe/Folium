package com.greenaltambe.folium.data.sync

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

// kept apart from the reader's settings, which a backup carries: the login must not go with them
val Context.syncDataStore by preferencesDataStore(name = "sync")

const val KOOFR = "https://app.koofr.net/dav/Koofr"

/** Where this phone syncs to, and when it last did. The password is only ever kept sealed. */
class SyncSettings(private val store: DataStore<Preferences>) {
    private val address = stringPreferencesKey("address")
    private val user = stringPreferencesKey("user")
    private val password = stringPreferencesKey("password")
    private val device = stringPreferencesKey("device")
    private val last = longPreferencesKey("last")

    /** The server, or null when nothing is connected. */
    val serverFlow: Flow<String?> = store.data.map { p ->
        p[address].takeIf { !p[user].isNullOrEmpty() && !p[password].isNullOrEmpty() }
    }

    val lastFlow: Flow<Long?> = store.data.map { it[last] }

    suspend fun connect(server: String, email: String, secret: String) {
        store.edit {
            it[address] = server
            it[user] = email
            it[password] = Secret.seal(secret)
        }
    }

    suspend fun disconnect() {
        store.edit {
            it.remove(address); it.remove(user); it.remove(password); it.remove(last)
        }
    }

    /** The connection, or null if there is none or its password cannot be opened any more. */
    suspend fun dav(): WebDav? {
        val p = store.data.first()
        val secret = p[password]?.let(Secret::open) ?: return null
        return WebDav(p[address] ?: return null, p[user] ?: return null, secret)
    }

    /** A name for this phone among the others, made once. */
    suspend fun device(): String {
        store.data.first()[device]?.let { return it }
        val fresh = UUID.randomUUID().toString().take(8)
        store.edit { it[device] = it[device] ?: fresh }
        return store.data.first()[device] ?: fresh
    }

    suspend fun synced(at: Long) {
        store.edit { it[last] = at }
    }
}
