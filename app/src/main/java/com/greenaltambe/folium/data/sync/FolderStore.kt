package com.greenaltambe.folium.data.sync

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A folder the reader picked, which something else, such as Syncthing, keeps the same on their
 * devices. No account and no server of ours or anyone's.
 */
class FolderStore(private val context: Context, private val tree: Uri) : SyncStore {
    private fun root(): DocumentFile = DocumentFile.fromTreeUri(context, tree)
        ?.takeIf { it.isDirectory && it.canWrite() }
        ?: throw SyncFailure("Cannot open the folder. Choose it again")

    private fun inside(folder: String) = root().findFile(folder)?.takeIf { it.isDirectory }

    private fun file(path: String) =
        inside(path.substringBefore('/'))?.findFile(path.substringAfter('/'))

    override suspend fun folder(folder: String): Unit = withContext(Dispatchers.IO) {
        if (inside(folder) == null && root().createDirectory(folder) == null) {
            throw SyncFailure("Cannot write to the folder")
        }
    }

    override suspend fun list(folder: String): List<String> = withContext(Dispatchers.IO) {
        inside(folder)?.listFiles()?.filter { it.isFile }?.mapNotNull { it.name }.orEmpty()
    }

    override suspend fun get(path: String): ByteArray? = withContext(Dispatchers.IO) {
        file(path)?.let { found ->
            context.contentResolver.openInputStream(found.uri)?.use { it.readBytes() }
        }
    }

    override suspend fun put(path: String, bytes: ByteArray): Unit = withContext(Dispatchers.IO) {
        // the plainest type, so that no ending is added to the name
        val target = file(path)
            ?: inside(path.substringBefore('/'))
                ?.createFile("application/octet-stream", path.substringAfter('/'))
            ?: throw SyncFailure("Cannot write to the folder")
        context.contentResolver.openOutputStream(target.uri, "wt")?.use { it.write(bytes) }
            ?: throw SyncFailure("Cannot write to the folder")
    }
}
