package com.greenaltambe.folium.data.preferences

import android.content.Context
import android.graphics.fonts.Font
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.DataInputStream
import java.io.File
import java.io.InputStream

private const val MAX_BYTES = 30L * 1024 * 1024
private val extensions = setOf("ttf", "otf")

// "Name-BoldItalic", "Name-Italic-VariableFont_wght" and the like belong to the family "Name"
private val suffix = Regex(
    "([-_ ](bolditalic|boldoblique|bold|italic|oblique|regular|variable|variablefont[-_,a-z]*)|\\[[^]]*])$",
    RegexOption.IGNORE_CASE,
)

/**
 * The fonts the user has added. The files are copied into the app, so the originals can be
 * moved or deleted afterwards; files of one family are grouped together.
 */
class FontRepository(private val context: Context) {
    val directory = File(context.filesDir, "fonts")

    private val _fonts = MutableStateFlow<List<ReaderFont>>(emptyList())
    val fonts: StateFlow<List<ReaderFont>> = _fonts.asStateFlow()

    // read straight away: the first page shown may already need one of them
    init {
        refresh()
    }

    /** Copies the picked files in, and returns how many were not usable fonts. */
    suspend fun import(uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        directory.mkdirs()
        val failed = uris.count { uri -> runCatching { copy(uri) }.getOrDefault(false).not() }
        refresh()
        failed
    }

    /** The files of the fonts added. */
    fun files(): List<File> =
        directory.listFiles { file -> file.extension.lowercase() in extensions }.orEmpty().toList()

    /** Adds a font file from a backup; one of that name already here is left as it is. */
    suspend fun restore(name: String, input: InputStream) = withContext(Dispatchers.IO) {
        directory.mkdirs()
        if (!File(directory, name).exists()) add(name, input)
        refresh()
    }

    suspend fun delete(font: ReaderFont) = withContext(Dispatchers.IO) {
        font.faces.forEach { File(directory, it.path).delete() }
        refresh()
    }

    private fun copy(uri: Uri): Boolean {
        val name = context.contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
            ?: return false
        return context.contentResolver.openInputStream(uri)?.use { add(name, it) } ?: false
    }

    // [input] is read but left open: it may be one file among several
    private fun add(name: String, input: InputStream): Boolean {
        val extension = name.substringAfterLast('.', "").lowercase()
        if (extension !in extensions) return false
        val base = name.substringBeforeLast('.').replace(Regex("[^\\p{L}\\p{N} _,\\[\\]-]"), " ").trim()
        if (base.isEmpty()) return false

        // copied under a temporary name, so a bad file never shows up in the list
        val temporary = File(directory, "import.tmp")
        try {
            temporary.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > MAX_BYTES) return false
                    output.write(buffer, 0, read)
                }
            }
            if (!isFont(temporary)) return false
            return temporary.renameTo(File(directory, "$base.$extension"))
        } finally {
            temporary.delete()
        }
    }

    private fun isFont(file: File): Boolean {
        if (tables(file) == null) return false
        // newer phones can also check that the system is able to load it
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                runCatching { Font.Builder(file).build() }.isSuccess
    }

    // the names of the tables in a TrueType or OpenType file; null if it is neither
    private fun tables(file: File): List<String>? = runCatching {
        DataInputStream(file.inputStream().buffered()).use { input ->
            val version = input.readInt()
            // 1.0, "OTTO" or "true"
            if (version != 0x00010000 && version != 0x4F54544F && version != 0x74727565) return null
            val count = input.readUnsignedShort()
            input.skipBytes(6)
            List(count) {
                val tag = ByteArray(4).also { input.readFully(it) }
                input.skipBytes(12)
                String(tag, Charsets.US_ASCII)
            }
        }
    }.getOrNull()

    private fun refresh() {
        val files = directory.listFiles { file -> file.extension.lowercase() in extensions }.orEmpty()
        val imported = files.groupBy { file ->
            var family = file.nameWithoutExtension
            while (true) {
                val shorter = family.replace(suffix, "")
                if (shorter == family || shorter.isBlank()) break
                family = shorter
            }
            // a name of its own, apart from the bundled font of the same name
            if (ReaderFonts.all.any { it.cssName.equals(family, ignoreCase = true) }) "$family (yours)"
            else family
        }.map { (family, faces) ->
            ReaderFont(
                cssName = family,
                faces = faces.map { file ->
                    val style = file.nameWithoutExtension.lowercase()
                    val variable = "fvar" in tables(file).orEmpty()
                    FontFaceSpec(
                        path = file.name,
                        // a variable font covers every weight in one file
                        weight = when {
                            variable -> "100 900"
                            Regex("[-_ ]bold(italic|oblique)?$").containsMatchIn(style) -> "700"
                            else -> "400"
                        },
                        style = if ("italic" in style || "oblique" in style) "italic" else "normal",
                        imported = true,
                    )
                }.sortedBy { it.style != "normal" || it.weight == "700" }, // the plain face first
            )
        }.sortedBy { it.cssName.lowercase() }

        ReaderFonts.imported = imported
        _fonts.value = imported
    }
}
