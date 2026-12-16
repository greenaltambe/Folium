package com.greenaltambe.folium.data.sync

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext

/**
 * Runs syncs, one at a time, and says how the last went. It belongs to the app, so what it says
 * is still there when the page that started it has been left.
 */
class Syncer(
    private val settings: SyncSettings,
    private val library: SyncedLibrary,
    private val openFolder: (String) -> SyncStore,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val lock = Mutex()
    private val _running = MutableStateFlow(false)
    private val _said = MutableStateFlow<String?>(null)
    val running: StateFlow<Boolean> = _running
    val said: StateFlow<String?> = _said

    /** Tests the login and, if it works, keeps it and syncs for the first time. */
    suspend fun connect(server: String, email: String, secret: String) = attempt {
        WebDav(server, email.trim(), secret).check()
        settings.connect(server.trim(), email.trim(), secret)
        sync()
    }

    private var lastAuto = 0L

    /**
     * Syncs of its own accord, as when the app opens: only if connected, and not again within
     * [gap], so that going in and out of books does not keep the network busy.
     */
    suspend fun auto(gap: Long = 2 * 60_000L) {
        val at = clock()
        if (at - lastAuto < gap) return
        if (settings.targetFlow.first() == null) return
        lastAuto = at
        now(quietly = true)
    }

    /** Syncs through the folder at [uri] from now on. */
    suspend fun connectFolder(uri: String) = attempt {
        settings.connectFolder(uri)
        sync()
    }

    /** Syncs if connected. [quietly] leaves what is said alone unless it goes wrong. */
    suspend fun now(quietly: Boolean = false) = attempt(quietly) { sync() }

    private suspend fun sync(): String {
        val store = settings.folder()?.let(openFolder) ?: settings.dav()
            ?: throw SyncFailure("Enter the app password again")
        val result = Sync(store, library, settings.device()).run()
        settings.synced(clock())
        return if (result.devices > 1) "Synced with ${result.devices - 1} other device" +
                if (result.devices > 2) "s" else ""
        else "Synced. No other device has synced yet"
    }

    private suspend fun attempt(quietly: Boolean = false, work: suspend () -> String) {
        if (!lock.tryLock()) return // one is running already
        _running.value = true
        if (!quietly) _said.value = null
        try {
            // once begun it is finished, though the page be left
            val said = withContext(Dispatchers.IO + NonCancellable) {
                try { work() } catch (e: SyncFailure) { "Could not sync: ${e.message}" }
                catch (e: Exception) {
                    Log.w("Sync", "failed", e)
                    "Could not sync"
                }
            }
            if (!quietly || said.startsWith("Could not")) _said.value = said
        } finally {
            _running.value = false
            lock.unlock()
        }
    }
}
