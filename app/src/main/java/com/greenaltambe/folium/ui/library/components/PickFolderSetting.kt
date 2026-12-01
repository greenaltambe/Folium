package com.greenaltambe.folium.ui.library.components

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile


@Composable
fun PickFolderSetting(
    onFolderPickerClick: (String, String) -> Unit, modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        uri?.let { treeUri ->
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            try {
                context.contentResolver.takePersistableUriPermission(treeUri, flags)
            } catch (_: SecurityException) {
                // Some providers or already-granted URIs may throw if flags aren't persistable
            }

            val docFile = DocumentFile.fromTreeUri(context, treeUri)
            val selectedFolderName = docFile?.name ?: treeUri.lastPathSegment ?: "Unknown folder"
            val selectedUriString = treeUri.toString()
            onFolderPickerClick(selectedFolderName, selectedUriString)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = "Storage",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        ListItem(
            headlineContent = { Text("Pick folder") },
            supportingContent = { Text("Choose where Folium scans for books") },
            leadingContent = {
                Icon(
                    imageVector = Icons.Default.CreateNewFolder, contentDescription = null
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .clickable { launcher.launch(null) })
    }
}
