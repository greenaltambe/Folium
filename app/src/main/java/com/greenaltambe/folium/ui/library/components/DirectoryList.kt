package com.greenaltambe.folium.ui.library.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.data.db.ScanDirectory


@Composable
fun DirectoryList(
    scanDirectoryList: List<ScanDirectory>,
    onRemoveDirectoryClicked: (ScanDirectory) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = "Scanned Folders",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )

        if (scanDirectoryList.isEmpty()) {
            Text(
                text = "No folders added yet. Tap \"Pick folder\" above to add one.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(
                    items = scanDirectoryList,
                    key = { directory -> directory.uri }
                ) { directory ->
                    ListItem(headlineContent = {
                        Text(
                            text = directory.displayName,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }, supportingContent = {
                        Text(
                            text = directory.uri, // Adjust if your property is named uriString
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }, leadingContent = {
                        Icon(
                            imageVector = Icons.Default.Folder, contentDescription = null
                        )
                    }, trailingContent = {
                        IconButton(onClick = { onRemoveDirectoryClicked(directory) }) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Remove folder"
                            )
                        }
                    })
                }
            }
        }
    }
}