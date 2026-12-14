package com.greenaltambe.folium.ui.library.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.FoliumApplication
import com.greenaltambe.folium.data.duration
import com.greenaltambe.folium.ui.icons.Ph
import com.greenaltambe.folium.ui.reader.components.ActionRow
import com.greenaltambe.folium.ui.reader.components.BouncyChip
import com.greenaltambe.folium.ui.reader.components.RowGroup

/** Reading brought over from Moon+ Reader: the file is looked through, then asked about. */
@Composable
internal fun MoonSetting() {
    val context = LocalContext.current.applicationContext
    val moon = (context as FoliumApplication).container.moonImport
    val busy = moon.busy
    val plan = moon.plan
    val said = moon.said

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) moon.look(uri)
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
                    onClick = moon::bring,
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
