package com.greenaltambe.folium.data.dictionary

import java.util.Locale
import java.io.FileOutputStream
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.launch
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import java.net.URL
import java.net.HttpURLConnection
import android.content.Context
import com.greenaltambe.folium.data.preferences.SavedSetting
import com.greenaltambe.folium.data.preferences.savedSetting
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import java.io.File
import java.io.InputStream
import java.util.zip.GZIPInputStream
import java.util.zip.ZipInputStream

private const val MOST_BYTES = 800L * 1024 * 1024 // unpacked, all files of one import

/** A download under way: [done] is 0 to 1, or null while it is being unpacked. */
data class Download(val address: String, val done: Float?, val failed: Boolean = false)

/** An installed offline dictionary. */
data class Dictionary(val id: String, val name: String)

/** A dictionary looked up on the internet. */
enum class OnlineSource(val label: String, val onAtFirst: Boolean) {
    WIKTIONARY("Wiktionary", true),
    WIKIPEDIA("Wikipedia", true),
    MERRIAM_WEBSTER("Merriam-Webster", false), // needs the user's own key
    URBAN("Urban Dictionary", false), // slang, often crude
    TRANSLATION("Translation", false),
}

/**
 * The dictionaries the user has: StarDict files copied into the app, and which online ones are
 * switched on.
 */
class DictionaryRepository(private val context: Context) {
    // kept out of backups: they are large and can be imported again
    private val directory = File(context.noBackupFilesDir, "dictionaries")
    private val settings = context.getSharedPreferences("dictionaries", Context.MODE_PRIVATE)
    private val opened = mutableMapOf<String, StarDict>()

    private val _installed = MutableStateFlow<List<Dictionary>>(emptyList())
    val installed: StateFlow<List<Dictionary>> = _installed.asStateFlow()

    private val _online = MutableStateFlow(switchedOn())
    val online: StateFlow<List<OnlineSource>> = _online.asStateFlow()

    // downloads carry on when the settings are closed
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val importing = Mutex() // one at a time: they share the folders used along the way
    private var download: Job? = null

    private val _downloading = MutableStateFlow<Download?>(null)
    val downloading: StateFlow<Download?> = _downloading.asStateFlow()

    init {
        refresh()
    }

    fun download(dictionary: DownloadableDictionary) {
        if (download?.isActive == true) return
        _downloading.value = Download(dictionary.address, 0f)
        download = scope.launch {
            // named after the address, so a half-finished one is found again
            val file = File(context.cacheDir, "dictionary-${dictionary.address.hashCode()}.part")
            val tag = File(context.cacheDir, "${file.name}.tag")
            var keep = false
            try {
                keep = true // whatever arrives can be built on
                fetch(dictionary, file, tag)
                keep = false
                _downloading.value = Download(dictionary.address, null)
                val added = importFrom(
                    listOf(dictionary.address.substringAfterLast('/') to { file.inputStream() })
                )
                _downloading.value =
                    if (added > 0) null else Download(dictionary.address, null, failed = true)
            } catch (error: CancellationException) {
                keep = false // cancelled on purpose
                _downloading.value = null
                throw error
            } catch (error: Exception) {
                android.util.Log.w("Dictionary", "Download failed", error)
                _downloading.value = Download(dictionary.address, null, failed = true)
            } finally {
                if (!keep) {
                    file.delete()
                    tag.delete()
                }
            }
        }
    }

    fun cancelDownload() {
        download?.cancel()
    }

    private suspend fun fetch(dictionary: DownloadableDictionary, to: File, tag: File) {
        val connection = URL(dictionary.address).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 30_000
            connection.setRequestProperty("User-Agent", "Folium/1.0 (Android e-book reader)")
            // the rest of it, but only if the file there is still the one begun
            val had = to.length()
            val version = if (tag.exists()) tag.readText() else ""
            if (had > 0 && version.isNotEmpty()) {
                connection.setRequestProperty("Range", "bytes=$had-")
                connection.setRequestProperty("If-Range", version)
            }
            val code = connection.responseCode
            if (code == 416) to.delete() // nothing sensible left to ask for: start over next time
            check(code == 200 || code == 206) { "HTTP $code" }
            val resumed = code == 206
            tag.writeText(connection.getHeaderField("ETag").orEmpty())
            val before = if (resumed) had else 0L
            val length = connection.contentLengthLong.takeIf { it > 0 }?.plus(before)
                ?: dictionary.bytes
            connection.inputStream.use { input ->
                FileOutputStream(to, resumed).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var total = before
                    var shown = 0
                    while (true) {
                        currentCoroutineContext().ensureActive() // stops when cancelled
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        check(total <= MOST_BYTES) { "too large" }
                        output.write(buffer, 0, read)
                        val percent = if (length > 0) (total * 100 / length).toInt() else 0
                        if (percent != shown) {
                            shown = percent
                            _downloading.value =
                                Download(dictionary.address, (percent / 100f).coerceAtMost(1f))
                        }
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    fun setOnline(source: OnlineSource, on: Boolean) {
        settings.edit { putBoolean(source.name, on) }
        _online.value = switchedOn()
    }

    /** The settings of the dictionaries, for a backup. The user's own key is left out of it. */
    fun savedSettings(): List<SavedSetting> = settings.all
        .filterKeys { it != "merriam_key" }
        .mapNotNull { (name, value) -> savedSetting(name, value) }

    fun restoreSettings(saved: List<SavedSetting>) {
        settings.edit {
            saved.filter { it.name != "merriam_key" }.forEach { (name, type, value) ->
                when (type) {
                    "boolean" -> putBoolean(name, value.toBoolean())
                    "float" -> value.toFloatOrNull()?.let { putFloat(name, it) }
                    "string" -> putString(name, value)
                }
            }
        }
        _online.value = switchedOn()
        _order.value = savedOrder()
        _hidden.value = savedHidden()
        _web.value = savedWeb()
        _defineOnLongPress.value = settings.getBoolean("define_on_long_press", false)
    }

    private fun savedOrder() =
        settings.getString("order", "").orEmpty().split("\n").filter { it.isNotEmpty() }

    private fun savedHidden() =
        settings.getString("hidden", "").orEmpty().split("\n").filter { it.isNotEmpty() }.toSet()

    private fun switchedOn() =
        OnlineSource.entries.filter { settings.getBoolean(it.name, it.onAtFirst) }

    // ids of installed ones and names of online ones, in the order chosen; others follow
    private val _order = MutableStateFlow(savedOrder())
    val order: StateFlow<List<String>> = _order.asStateFlow()

    /** Keeps [shown], the dictionaries as they are listed now, in that order. */
    fun setOrder(shown: List<String>) {
        // the switched off ones are remembered behind them
        val all = shown + _order.value.filter { it !in shown }
        settings.edit { putString("order", all.joinToString("\n")) }
        _order.value = all
    }

    // installed ones kept but not shown
    private val _hidden = MutableStateFlow(savedHidden())
    val hidden: StateFlow<Set<String>> = _hidden.asStateFlow()

    fun setShown(id: String, shown: Boolean) {
        val now = if (shown) _hidden.value - id else _hidden.value + id
        settings.edit { putString("hidden", now.joinToString("\n")) }
        _hidden.value = now
    }

    private val _web = MutableStateFlow(savedWeb())
    val web: StateFlow<List<WebDictionary>> = _web.asStateFlow()

    private fun savedWeb() =
        settings.getString("web", null)?.let(::readWebDictionaries) ?: startingWebDictionaries

    fun setWeb(all: List<WebDictionary>) {
        settings.edit { putString("web", writeWebDictionaries(all)) }
        _web.value = savedWeb()
    }

    private val _defineOnLongPress =
        MutableStateFlow(settings.getBoolean("define_on_long_press", false))
    val defineOnLongPress: StateFlow<Boolean> = _defineOnLongPress.asStateFlow()

    fun setDefineOnLongPress(on: Boolean) {
        settings.edit { putBoolean("define_on_long_press", on) }
        _defineOnLongPress.value = on
    }

    /** The language the translation card translates into; the phone's to begin with. */
    var translateTo: String
        get() = settings.getString("translate_to", null) ?: Locale.getDefault().language
        set(value) = settings.edit { putString("translate_to", value) }

    /** How large meanings are shown, as a multiple of the usual size. */
    var textScale: Float
        get() = settings.getFloat("text_scale", 1f)
        set(value) = settings.edit { putFloat("text_scale", value) }

    /** The user's own key for Merriam-Webster, free for them to get. */
    var merriamKey: String
        get() = settings.getString("merriam_key", "").orEmpty()
        set(value) = settings.edit { putString("merriam_key", value.trim()) }

    /** Meanings of [word] in one installed dictionary, trying its plain forms too. */
    suspend fun lookup(id: String, word: String): List<Pair<String, String>> =
        withContext(Dispatchers.IO) {
            val dictionary = synchronized(opened) {
                opened.getOrPut(id) { StarDict(File(directory, id)) }
            }
            formsOf(word).firstNotNullOfOrNull { form ->
                dictionary.lookup(form).takeIf { it.isNotEmpty() }
            }.orEmpty()
        }

    suspend fun delete(dictionary: Dictionary) = withContext(Dispatchers.IO) {
        synchronized(opened) { opened.remove(dictionary.id) }
        File(directory, dictionary.id).deleteRecursively()
        refresh()
    }

    /**
     * Takes archives (.zip, .tar, .tar.gz, .tar.bz2, .tar.xz) or the loose files of a dictionary,
     * and returns how many dictionaries were added.
     */
    suspend fun import(uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        importFrom(
            uris.mapNotNull { uri ->
                val name = runCatching { nameOf(uri) }.getOrNull() ?: return@mapNotNull null
                name to { context.contentResolver.openInputStream(uri) ?: error("unreadable") }
            }
        )
    }

    private suspend fun importFrom(files: List<Pair<String, () -> InputStream>>): Int =
        importing.withLock {
        val staging = File(context.cacheDir, "dictionary-import")
        staging.deleteRecursively()
        staging.mkdirs()
        var left = MOST_BYTES

        // flattened to plain file names, so nothing can be written outside the folder
        fun save(name: String, input: InputStream) {
            val plain = File(name).name
            if (partOf(plain) == null) return
            File(staging, plain).outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    left -= read
                    check(left >= 0) { "too large" }
                    output.write(buffer, 0, read)
                }
            }
        }

        fun untar(input: InputStream) {
            val tar = TarArchiveInputStream(input)
            while (true) {
                val entry = tar.nextEntry ?: break
                if (entry.isFile) save(entry.name, tar)
            }
        }

        try {
            files.forEach { (name, open) ->
                // one bad file does not stop the rest
                try {
                    val lower = name.lowercase()
                    open().buffered().use { input ->
                        when {
                            lower.endsWith(".zip") -> {
                                val zip = ZipInputStream(input)
                                while (true) {
                                    val entry = zip.nextEntry ?: break
                                    if (!entry.isDirectory) save(entry.name, zip)
                                }
                            }

                            lower.endsWith(".tar.gz") || lower.endsWith(".tgz") ->
                                untar(GZIPInputStream(input))

                            lower.endsWith(".tar.bz2") -> untar(BZip2CompressorInputStream(input))
                            lower.endsWith(".tar.xz") -> untar(XZCompressorInputStream(input))
                            lower.endsWith(".tar") -> untar(input)
                            else -> save(name, input)
                        }
                    }
                } catch (error: Exception) {
                    android.util.Log.w("Dictionary", "Could not read a file", error)
                }
            }
            staging.listFiles().orEmpty()
                .filter { it.name.endsWith(".ifo", ignoreCase = true) }
                .count { runCatching { install(it) }.getOrDefault(false) }
                .also { refresh() }
        } finally {
            staging.deleteRecursively()
        }
    }

    // moves the files that go with one .ifo into a folder of their own, unpacked
    private fun install(ifo: File): Boolean {
        val base = ifo.name.dropLast(4)
        val files = ifo.parentFile?.listFiles().orEmpty()
        fun find(vararg endings: String) = endings.firstNotNullOfOrNull { ending ->
            files.firstOrNull { it.name.equals(base + ending, ignoreCase = true) }
        }

        val idx = find(".idx", ".idx.gz") ?: return false
        val dict = find(".dict", ".dict.dz") ?: return false
        val id = base.replace(Regex("[^\\p{L}\\p{N}_-]"), "_").take(60).ifBlank { "dictionary" }
        val temporary = File(directory, "import.tmp")
        temporary.deleteRecursively()
        temporary.mkdirs()

        fun copy(from: File, to: String) {
            val packed = from.name.endsWith(".gz", true) || from.name.endsWith(".dz", true)
            from.inputStream().buffered().use { raw ->
                val input = if (packed) GZIPInputStream(raw) else raw
                File(temporary, to).outputStream().use { input.copyTo(it) }
            }
        }
        copy(ifo, "info.ifo")
        copy(idx, "words.idx")
        // a dictzip file can be read as it is, which saves most of the room
        if (dict.name.endsWith(".dz", true) && DictZip.open(dict) != null) {
            dict.copyTo(File(temporary, "words.dict.dz"))
        } else copy(dict, "words.dict")
        find(".syn", ".syn.dz")?.let { copy(it, "words.syn") }

        synchronized(opened) { opened.remove(id) }
        val folder = File(directory, id)
        folder.deleteRecursively()
        return temporary.renameTo(folder)
    }

    private fun partOf(name: String): String? {
        val lower = name.lowercase()
        return listOf(".ifo", ".idx", ".idx.gz", ".dict", ".dict.dz", ".syn", ".syn.dz")
            .firstOrNull { lower.endsWith(it) }
    }

    private fun nameOf(uri: Uri): String? = context.contentResolver
        .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { if (it.moveToFirst()) it.getString(0) else null }

    private fun refresh() {
        _installed.value = directory.listFiles { file -> File(file, "info.ifo").exists() }.orEmpty()
            .filter { it.name != "import.tmp" }
            .map { folder ->
                // the English one calls itself just "en-en"
                val name = if (folder.name == englishDictionary.id) englishDictionary.name
                else runCatching { StarDict(folder).name }.getOrDefault(folder.name)
                Dictionary(folder.name, name)
            }
            .sortedBy { it.name.lowercase() }
    }
}

