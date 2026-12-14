package com.greenaltambe.folium.ui.journal

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.ui.icons.Ph
import com.greenaltambe.folium.ui.reader.components.ActionRow
import com.greenaltambe.folium.ui.reader.components.RowGroup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** At the foot of the words: saves them all to a file for Anki. */
@Composable
internal fun ExportWords(csv: () -> String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(csv)
    val save = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val done = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri, "wt")!!
                        .use { it.write(latest().toByteArray()) }
                }.isSuccess
            }
            Toast.makeText(
                context, if (done) "Words exported" else "Couldn't write the file",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
    Box(Modifier.padding(start = 16.dp, top = 24.dp, end = 16.dp)) {
        RowGroup {
            ActionRow(
                "Export for Anki", Ph.ArrowSquareOut, detail = "All words, as a CSV file",
                onClick = { save.launch("folium-words.csv") },
            )
        }
    }
}
