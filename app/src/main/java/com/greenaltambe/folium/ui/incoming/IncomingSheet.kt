package com.greenaltambe.folium.ui.incoming

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.ui.icons.Ph
import com.greenaltambe.folium.ui.library.components.Cover
import com.greenaltambe.folium.ui.library.components.FRONT
import com.greenaltambe.folium.ui.library.components.LIFT
import com.greenaltambe.folium.ui.reader.components.ActionRow
import com.greenaltambe.folium.ui.reader.components.BouncyChip
import com.greenaltambe.folium.ui.reader.components.ReaderSheet
import com.greenaltambe.folium.ui.reader.components.RowGroup
import com.greenaltambe.folium.ui.reader.components.SheetTitle

/** Asks what to do with a book that came from elsewhere. */
@Composable
internal fun IncomingSheet(incoming: IncomingBooks) {
    val open = incoming.offer
    // kept while the sheet slides away
    var last by remember { mutableStateOf(open) }
    if (open != null) last = open
    val offer = last ?: return

    val booksFolder = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { if (it != null) incoming.useBooksFolder(it) }
    val otherFolder = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { if (it != null) incoming.useOtherFolder(it) }

    ReaderSheet(
        visible = open != null,
        onDismiss = incoming::dismiss,
        heightFraction = 0.7f,
        header = { SheetTitle("Not in your library yet") },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(Modifier.size(width = 96.dp, height = 144.dp).dropShadow(FRONT, LIFT)) {
                    Cover(
                        offer.title, offer.author, offer.cover, Modifier.fillMaxSize(),
                        shape = FRONT,
                    )
                }
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        offer.title,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                    offer.author?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            val destination = offer.destination
            if (destination != null) RowGroup {
                ActionRow(
                    destination.shown, Ph.Folder, detail = "Save to · tap to change",
                    trailing = Ph.CaretRight,
                    enabled = !offer.saving,
                    onClick = { otherFolder.launch(null) },
                )
            }
            offer.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            BouncyChip(
                onClick = {
                    if (destination == null) booksFolder.launch(null) else incoming.add()
                },
                selected = !offer.saving,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    when {
                        offer.saving -> "Saving…"
                        destination == null -> "Choose your books folder"
                        else -> "Add to library and read"
                    }
                )
            }
            BouncyChip(
                onClick = { if (!offer.saving) incoming.justRead() },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Just read") }
        }
    }
}
