package com.greenaltambe.folium.ui.library.components

import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.FoliumApplication
import com.greenaltambe.folium.ui.icons.Ph
import com.greenaltambe.folium.ui.reader.components.ActionRow
import com.greenaltambe.folium.ui.reader.components.RowGroup
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Saving what has been done with the library to a file, and bringing it back. */
@Composable
fun BackupSetting(modifier: Modifier = Modifier) {
    val context = LocalContext.current.applicationContext
    val backup = (context as FoliumApplication).container.libraryBackup
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var said by rememberSaveable { mutableStateOf<String?>(null) }

    fun run(failed: String, work: suspend () -> String) {
        busy = true
        said = null
        scope.launch {
            said = try {
                // once begun it is finished, though the page be left
                withContext(Dispatchers.IO + NonCancellable) { work() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Backup", failed, e)
                failed
            }
            busy = false
        }
    }

    val save = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        run("Could not save the file") {
            val text = backup.export()
            checkNotNull(context.contentResolver.openOutputStream(uri, "wt"))
                .use { it.write(text.toByteArray()) }
            "Saved"
        }
    }
    val load = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        run("Could not read that file. Is it a Folium backup?") {
            val text = checkNotNull(context.contentResolver.openInputStream(uri))
                .use { it.readBytes().decodeToString() }
            val books = backup.import(text)
            if (books == 1) "Imported 1 book's data" else "Imported data for $books books"
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 16.dp),
    ) {
        RowGroup("Backup") {
            ActionRow(
                "Export library data", Ph.ArrowSquareOut,
                "Status, series, collections, places and highlights. Not the books",
                enabled = !busy,
            ) { save.launch("folium-${LocalDate.now()}.json") }
            ActionRow(
                "Import library data", Ph.DownloadSimple,
                "Adds to what is here. Nothing is removed", enabled = !busy,
            ) { load.launch(arrayOf("*/*")) }
        }
        said?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}
