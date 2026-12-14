package com.greenaltambe.folium.ui.library.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import com.greenaltambe.folium.FoliumApplication
import com.greenaltambe.folium.data.download.keepFolder
import com.greenaltambe.folium.ui.icons.Ph
import com.greenaltambe.folium.ui.reader.components.ActionRow
import com.greenaltambe.folium.ui.reader.components.SlidingTabs
import kotlinx.coroutines.launch

/** Where downloaded books go. */
@Composable
internal fun DownloadSetting() {
    val context = LocalContext.current
    val preferences = (context.applicationContext as FoliumApplication)
        .container.readerPreferencesRepository
    val folder by remember(preferences) { preferences.downloadFolderFlow }.collectAsState("")
    val one by remember(preferences) { preferences.downloadOneFolderFlow }.collectAsState(false)
    val scope = rememberCoroutineScope()
    val name = remember(folder) {
        folder.ifEmpty { null }?.let {
            runCatching { DocumentFile.fromTreeUri(context, it.toUri())?.name }.getOrNull()
        }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) scope.launch {
            runCatching { keepFolder(context, uri) }
                .onSuccess { preferences.setDownloadFolder(uri.toString()) }
        }
    }

    Text(
        text = "Downloads",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp),
    )
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(horizontal = 16.dp),
    ) {
        ActionRow(
            "Books folder", Ph.FolderOpen, detail = name ?: "Not chosen yet",
            trailing = Ph.CaretRight,
            onClick = { pick.launch(null) },
        )
        SlidingTabs(
            titles = listOf("Series or author folders", "One folder"),
            selected = if (one) 1 else 0,
            onSelected = { scope.launch { preferences.setDownloadOneFolder(it == 1) } },
        )
    }
}
