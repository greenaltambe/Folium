package com.greenaltambe.folium.ui.discover

import com.greenaltambe.folium.ui.reader.components.SlidingTabs
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.ui.reader.components.BouncyChip
import com.greenaltambe.folium.ui.reader.components.ReaderSheet
import com.greenaltambe.folium.ui.reader.components.SheetTitle

/** Where another catalogue's address is given. */
@Composable
internal fun AddLibrarySheet(discover: DiscoverViewModel, open: Boolean, onDismiss: () -> Unit) {
    var address by remember(open) { mutableStateOf("") }
    var web by remember(open) { mutableStateOf(false) }
    fun add() = discover.add(address, web, onDismiss)
    fun leave() {
        discover.addError = null
        onDismiss()
    }

    ReaderSheet(
        visible = open,
        onDismiss = ::leave,
        heightFraction = 0.6f,
        header = { SheetTitle("Add a library") },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            SlidingTabs(
                titles = listOf("Catalogue", "Website"),
                selected = if (web) 1 else 0,
                onSelected = {
                    web = it == 1
                    discover.addError = null
                },
            )
            Text(
                if (web) "Browse a site here. EPUB books you download from it can be saved " +
                        "to your folders. Only add sites you trust."
                else "Give the address of an OPDS catalogue. Many online libraries and home " +
                        "servers, such as Calibre's, have one.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            TextField(
                value = address,
                onValueChange = {
                    address = it
                    discover.addError = null
                },
                singleLine = true,
                placeholder = { Text("https://…") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go,
                    autoCorrectEnabled = false,
                ),
                keyboardActions = KeyboardActions(onGo = { add() }),
                shape = CircleShape,
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            discover.addError?.let {
                Text(
                    it, color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
            BouncyChip(onClick = ::add, selected = true, modifier = Modifier.fillMaxWidth()) {
                Text(if (discover.adding) "Looking…" else "Add")
            }
        }
    }
}
