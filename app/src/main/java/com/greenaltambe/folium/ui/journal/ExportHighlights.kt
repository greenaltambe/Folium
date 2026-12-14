package com.greenaltambe.folium.ui.journal

import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.greenaltambe.folium.data.download.safeName
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Asks where to save, then writes what [text] makes there. The result is called with a book's
 * hash and title to export that one, or with nothing for everything listed.
 */
@Composable
internal fun rememberHighlightExport(
    text: suspend (only: String?) -> String,
): (only: String?, title: String?) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(text)
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    val save = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val said = try {
                val made = latest(chosen).toByteArray()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(made) }
                }
                "Highlights exported"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Export", "Could not export the highlights", e)
                "Couldn't write the file"
            }
            Toast.makeText(context, said, Toast.LENGTH_SHORT).show()
        }
    }
    return { only, title ->
        chosen = only
        val name = title?.let(::safeName)?.ifEmpty { null }
        save.launch(if (name == null) "folium-highlights.md" else "$name - highlights.md")
    }
}
