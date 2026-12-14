package com.greenaltambe.folium.ui.library.components

import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.greenaltambe.folium.data.duration
import com.greenaltambe.folium.data.moon.MoonPlan
import com.greenaltambe.folium.ui.icons.Ph
import com.greenaltambe.folium.ui.reader.components.ActionRow
import com.greenaltambe.folium.ui.reader.components.BouncyChip
import com.greenaltambe.folium.ui.reader.components.RowGroup
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Reading brought over from Moon+ Reader: the file is looked through, then asked about. */
@Composable
internal fun MoonSetting() {
    val context = LocalContext.current.applicationContext
    val moon = (context as FoliumApplication).container.moonImport
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var plan by remember { mutableStateOf<MoonPlan?>(null) }
    var said by rememberSaveable { mutableStateOf<String?>(null) }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        plan = null
        said = "Looking through the backup…"
        scope.launch {
            try {
                plan = moon.read(uri)
                said = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("MoonImport", "Could not read the backup", e)
                said = "Could not read that file. Is it a Moon+ Reader backup (.mrpro)?"
            }
            busy = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RowGroup("Moon+ Reader") {
            ActionRow(
                "Import from Moon+ Reader", Ph.DownloadSimple,
                "Reading history, places and highlights. Add your book folders first",
                enabled = !busy,
            ) { pick.launch(arrayOf("*/*")) }
        }
        plan?.let { found ->
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 20.dp),
            ) {
                Text(
                    "${duration(found.millis)} of reading over ${found.days} days, in " +
                            "${found.withTime} books. ${found.here} of them are in your library; " +
                            "the rest are counted under their file names. " +
                            "${found.places} books can have their place set, and " +
                            "${found.highlights} highlights can be looked for." +
                            if (found.elsewhere == 0) "" else
                                " ${found.elsewhere} more are in books not in your library.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                BouncyChip(
                    onClick = {
                        if (busy) return@BouncyChip
                        busy = true
                        scope.launch {
                            said = try {
                                // once begun it is finished, though the page be left
                                val missed = withContext(NonCancellable) {
                                    moon.keep(found) { said = "Importing $it of ${found.books.size}…" }
                                }
                                if (missed == 0) "Imported. See Statistics and Journal."
                                else "Imported. $missed highlights could not be found in their books."
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Log.w("MoonImport", "Could not import", e)
                                "The import stopped part way. Trying again is safe."
                            }
                            plan = null
                            busy = false
                        }
                    },
                    selected = true,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (busy) "Importing…" else "Import") }
            }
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
