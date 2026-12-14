package com.greenaltambe.folium.ui.discover

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.ui.reader.components.BouncyChip
import com.greenaltambe.folium.ui.reader.components.ReaderSheet
import com.greenaltambe.folium.ui.reader.components.SheetTitle

private const val SITE = "https://www.gutenberg.org"
private const val DONATE = "https://www.gutenberg.org/donate/"

/** What Discover is, and whose books these are. Shown on the first visit. */
@Composable
internal fun AboutDiscoverSheet(open: Boolean, onDismiss: () -> Unit) {
    val links = LocalUriHandler.current
    // a phone may have no browser to hand it to
    fun go(url: String) {
        runCatching { links.openUri(url) }
    }

    ReaderSheet(
        visible = open,
        onDismiss = onDismiss,
        heightFraction = 0.75f,
        header = { SheetTitle("About Discover") },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            Part(
                "Project Gutenberg",
                "The books here come from Project Gutenberg, a free library begun by Michael " +
                        "Hart in 1971. Volunteers type, proofread and look after its books, " +
                        "more than 70,000 of them.",
            )
            Part(
                "Free to read",
                "Its books are in the public domain in the United States. Copyright differs " +
                        "between countries, so check the law where you live.",
            )
            Part(
                "Your libraries",
                "Tap the Discover name to add other catalogues and websites. Folium is not " +
                        "connected with Project Gutenberg or any library you add.",
            )
            BouncyChip(onClick = { go(SITE) }, modifier = Modifier.fillMaxWidth()) {
                Text("Visit gutenberg.org")
            }
            BouncyChip(onClick = { go(DONATE) }, modifier = Modifier.fillMaxWidth()) {
                Text("Donate to Project Gutenberg")
            }
            BouncyChip(onClick = onDismiss, selected = true, modifier = Modifier.fillMaxWidth()) {
                Text("Start browsing")
            }
        }
    }
}

@Composable
private fun Part(title: String, text: String) {
    Column(Modifier.padding(horizontal = 8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
