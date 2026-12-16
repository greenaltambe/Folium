package com.greenaltambe.folium.ui.library.components

import android.content.Intent
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.FoliumApplication
import com.greenaltambe.folium.data.sync.KOOFR
import com.greenaltambe.folium.ui.icons.Ph
import com.greenaltambe.folium.ui.reader.components.ActionRow
import com.greenaltambe.folium.ui.reader.components.RowGroup
import kotlinx.coroutines.launch

/** Keeping places, highlights and the rest the same on every device, through a WebDAV folder. */
@Composable
fun SyncSetting(modifier: Modifier = Modifier) {
    val container = (LocalContext.current.applicationContext as FoliumApplication).container
    val settings = container.syncSettings
    val syncer = container.syncer
    val scope = rememberCoroutineScope()

    val target by remember(settings) { settings.targetFlow }.collectAsState(null)
    val context = LocalContext.current.applicationContext
    val last by remember(settings) { settings.lastFlow }.collectAsState(null)
    val running by syncer.running.collectAsState()
    val said by syncer.said.collectAsState()
    var leaving by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        // kept, so that it can still be reached after the phone restarts
        context.contentResolver.takePersistableUriPermission(
            uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
        scope.launch { syncer.connectFolder(uri.toString()) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier) {
        if (target == null) {
            Connect(running) { address, email, secret ->
                scope.launch { syncer.connect(address, email, secret) }
            }
            RowGroup("Or a folder") {
                ActionRow(
                    "Sync through a folder", Ph.FolderOpen,
                    detail = "One that Syncthing, or a similar app, keeps the same on your devices",
                    enabled = !running,
                ) { pick.launch(null) }
            }
        } else RowGroup("Sync") {
            ActionRow(
                "Sync now", Ph.ArrowsClockwise,
                detail = when {
                    running -> "Syncing…"
                    last != null -> "Last synced " + DateUtils.getRelativeTimeSpanString(
                        last!!, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS,
                    )
                    else -> "Not synced yet"
                },
                enabled = !running,
            ) { scope.launch { syncer.now() } }
            ActionRow(
                "Disconnect", Ph.Trash,
                detail = "Stops syncing on this phone. Files already in the folder stay",
                enabled = !running,
            ) { leaving = true }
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
        Text(
            "Syncs reading places, highlights, notes, bookmarks, status, collections, saved words " +
                    "and reading history, with what you remove. Not books or settings",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
    }

    if (leaving) AlertDialog(
        onDismissRequest = { leaving = false },
        title = { Text("Disconnect?") },
        text = { Text("This phone stops syncing and forgets the login. Nothing here is removed.") },
        confirmButton = {
            TextButton({
                leaving = false
                scope.launch { settings.disconnect() }
            }) { Text("Disconnect") }
        },
        dismissButton = { TextButton({ leaving = false }) { Text("Cancel") } },
    )
}

@Composable
private fun Connect(running: Boolean, connect: (String, String, String) -> Unit) {
    var address by rememberSaveable { mutableStateOf(KOOFR) }
    var email by rememberSaveable { mutableStateOf("") }
    var secret by remember { mutableStateOf("") } // never put away with the page's state

    RowGroup("Connect") {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Text(
                "Koofr, or any WebDAV folder. In Koofr's web app, open Preferences and make an " +
                        "app password under App passwords. Use that here, not your usual one.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Field(address, { address = it }, "Server address", KeyboardType.Uri)
            Field(email, { email = it }, "Email", KeyboardType.Email)
            Field(secret, { secret = it }, "App password", KeyboardType.Password, hidden = true)
            Button(
                onClick = { connect(address, email, secret); secret = "" },
                enabled = !running && address.isNotBlank() && email.isNotBlank() && secret.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (running) "Connecting…" else "Connect") }
        }
    }
}

@Composable
private fun Field(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    keyboard: KeyboardType,
    hidden: Boolean = false,
) {
    TextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (hidden) PasswordVisualTransformation()
        else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard, autoCorrectEnabled = false),
        shape = RoundedCornerShape(16.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}
