package com.greenaltambe.folium.data.sync

import com.greenaltambe.folium.data.backup.Backup
import com.greenaltambe.folium.data.backup.decode
import com.greenaltambe.folium.data.backup.encode

private const val FOLDER = "Folium"
private const val PREFIX = "folium-"
private const val SUFFIX = ".json"

/** The file a device keeps its part of the library in. */
internal fun fileOf(device: String) = "$PREFIX$device$SUFFIX"

/** The library as sync sees it: what it holds, and taking in what another device held. */
interface SyncedLibrary {
    suspend fun snapshot(withSettings: Boolean): Backup
    suspend fun absorb(backup: Backup, withSettings: Boolean): Int
}

/** What a sync did, for showing. */
data class SyncResult(val devices: Int, val books: Int)

/**
 * Brings this device and the others to the same library. Each device writes only its own file,
 * so two never overwrite each other: this one reads the others', takes what is new from them,
 * and then writes its own.
 */
class Sync(
    private val store: SyncStore,
    private val library: SyncedLibrary,
    private val device: String, // this device's name, which is only ever its own
) {
    suspend fun run(): SyncResult {
        store.folder(FOLDER)
        val mine = fileOf(device)
        val others = store.list(FOLDER)
            .filter { it.startsWith(PREFIX) && it.endsWith(SUFFIX) && it != mine }

        var books = 0
        var read = 0
        for (name in others) {
            val bytes = store.get("$FOLDER/$name") ?: continue
            val backup = try {
                decode(bytes.decodeToString())
            } catch (e: Exception) {
                continue // another device's file this version cannot read is left alone
            }
            books += library.absorb(backup, withSettings = false)
            read++
        }
        store.put("$FOLDER/$mine", encode(library.snapshot(withSettings = false)).toByteArray())
        return SyncResult(read + 1, books)
    }
}
