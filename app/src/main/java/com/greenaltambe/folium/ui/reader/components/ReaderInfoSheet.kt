package com.greenaltambe.folium.ui.reader.components

import androidx.compose.foundation.clickable
import android.net.Uri
import android.provider.DocumentsContract
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.text.HtmlCompat
import coil3.compose.AsyncImage
import com.greenaltambe.folium.data.db.Book
import com.greenaltambe.folium.data.parser.BookDetails
import com.greenaltambe.folium.data.parser.BookSession
import com.greenaltambe.folium.data.parser.details
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Everything about the open book: its cover, how far in the reader is, and what the file says.
 * Empty values are left out.
 */
@Composable
internal fun ReaderInfoSheet(
    visible: Boolean,
    session: BookSession,
    file: Book?,
    title: String,
    author: String,
    coverPath: String?,
    bookFraction: Float?,
    chapter: String?,
    chapterNumber: Int, // counted from 1; 0 if not in the contents
    chapterTimeLeft: String,
    bookTimeLeft: String,
    words: Int,
    characters: Int,
    onCoverClicked: (entry: String?) -> Unit, // the full-size one in the book, if found
    onDismiss: () -> Unit,
) {
    ReaderSheet(
        visible = visible,
        onDismiss = onDismiss,
        heightFraction = 0.92f,
        header = { SheetTitle("Book information") },
    ) {
        val context = LocalContext.current
        val details by produceState(BookDetails(), session) {
            value = withContext(Dispatchers.IO) { session.details() }
        }
        val path = file?.uri?.let { readablePath(it) }.orEmpty()

        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                AsyncImage(
                    model = coverPath,
                    contentDescription = "Cover",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .width(120.dp)
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .clickable(
                            enabled = coverPath != null,
                            onClickLabel = "Enlarge",
                            onClick = { onCoverClicked(details.coverEntry) },
                        ),
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(title, style = MaterialTheme.typography.titleLarge)
                    details.series?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        author,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            RowGroup("Where you are") {
                if (bookFraction != null) {
                    InfoLine("Read", "%.1f%%".format(bookFraction * 100))
                    LinearProgressIndicator(
                        progress = { bookFraction.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }
                if (chapterNumber > 0) {
                    InfoLine("Chapter", "%,d of %,d".format(chapterNumber, session.book.toc.size))
                }
                InfoBlock("Now reading", chapter)
                InfoLine("Left in chapter", chapterTimeLeft)
                InfoLine("Left in book", bookTimeLeft)
            }

            if (words > 0) {
                RowGroup("Length") {
                    InfoLine("Words", "%,d".format(words))
                    InfoLine("Characters", "%,d".format(characters))
                }
            }

            val description = details.description?.let {
                HtmlCompat.fromHtml(it, HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trim()
            }
            val language = details.language?.let { Locale.forLanguageTag(it).displayName }
            val about = listOf(
                details.publisher, details.published, language, description,
            ).any { !it.isNullOrEmpty() } || details.subjects.isNotEmpty()
            if (about) {
                RowGroup("About") {
                    InfoLine("Publisher", details.publisher)
                    InfoLine("Published", details.published)
                    InfoLine("Language", language)
                    InfoBlock("Subjects", details.subjects.joinToString(", "))
                    InfoBlock("Description", description)
                }
            }

            if (file != null) {
                RowGroup("File") {
                    InfoBlock("Name", path.substringAfterLast('/'))
                    InfoBlock("Folder", path.substringBeforeLast('/', ""))
                    InfoLine("Size", Formatter.formatShortFileSize(context, file.sizeBytes))
                }
            }
        }
    }
}

// "primary:Books/Name.epub" is how the phone's file picker names a file
private fun readablePath(uri: String): String {
    val parsed = Uri.parse(uri)
    val id = runCatching { DocumentsContract.getDocumentId(parsed) }.getOrNull()
    return (id ?: parsed.lastPathSegment.orEmpty()).substringAfter(':')
}

/** A short fact: its name on the left, the value on the right. */
@Composable
internal fun InfoLine(label: String, value: String?) {
    if (value.isNullOrEmpty()) return
    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

/** A long fact, under its name; it can be selected and copied. */
@Composable
internal fun InfoBlock(label: String, value: String?) {
    if (value.isNullOrEmpty()) return
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SelectionContainer { Text(value, style = MaterialTheme.typography.bodyMedium) }
    }
}
