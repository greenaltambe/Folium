package com.greenaltambe.folium.data.sync

/** The few things sync needs of wherever the devices meet: a folder, and files in it. */
interface SyncStore {
    /** Makes [folder], which may already be there. */
    suspend fun folder(folder: String)

    /** The names of the files in [folder]. */
    suspend fun list(folder: String): List<String>

    /** The file's bytes, or null where there is no such file. */
    suspend fun get(path: String): ByteArray?

    suspend fun put(path: String, bytes: ByteArray)
}
