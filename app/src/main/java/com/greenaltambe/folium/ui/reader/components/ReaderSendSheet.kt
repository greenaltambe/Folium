package com.greenaltambe.folium.ui.reader.components

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap

private fun Context.open(intent: Intent) {
    runCatching { startActivity(intent) }.onFailure {
        Toast.makeText(this, "Couldn't open it", Toast.LENGTH_SHORT).show()
    }
}

/**
 * Passes text on: to apps that work on selected text, such as translators and dictionaries, or
 * through the phone's share list.
 */
@Composable
internal fun ReaderSendSheet(visible: Boolean, text: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    // looked for each time it opens, so a newly installed app shows up
    val apps = remember(visible) {
        val manager = context.packageManager
        val look = Intent(Intent.ACTION_PROCESS_TEXT).setType("text/plain")
        manager.queryIntentActivities(look, 0)
            .filter { it.activityInfo.exported && it.activityInfo.packageName != context.packageName }
            .map {
                Triple(
                    it.loadLabel(manager).toString(),
                    it.loadIcon(manager).toBitmap(96, 96).asImageBitmap(),
                    it.activityInfo.packageName to it.activityInfo.name,
                )
            }
            .sortedBy { it.first.lowercase() }
    }

    ReaderSheet(
        visible = visible,
        onDismiss = onDismiss,
        heightFraction = 0.55f,
        header = {
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp)
        ) {
            SendRow("Share…", { Icon(Icons.Default.Share, null, Modifier.size(32.dp)) }) {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, text)
                context.open(Intent.createChooser(send, null))
                onDismiss()
            }
            apps.forEach { (label, icon, component) ->
                SendRow(label, { Image(icon, contentDescription = null, Modifier.size(32.dp)) }) {
                    context.open(
                        Intent(Intent.ACTION_PROCESS_TEXT).setType("text/plain")
                            .setClassName(component.first, component.second)
                            .putExtra(Intent.EXTRA_PROCESS_TEXT, text)
                            .putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)
                    )
                    onDismiss()
                }
            }
        }
    }
}

@Composable
private fun SendRow(label: String, icon: @Composable () -> Unit, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        icon()
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}
