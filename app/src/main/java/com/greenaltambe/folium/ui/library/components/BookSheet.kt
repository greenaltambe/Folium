package com.greenaltambe.folium.ui.library.components

import com.greenaltambe.folium.data.db.FAVOURITES
import com.greenaltambe.folium.ui.reader.components.ReaderImageViewer
import com.greenaltambe.folium.ui.reader.components.cardInset
import com.greenaltambe.folium.ui.reader.components.SheetTitle
import com.greenaltambe.folium.ui.reader.components.ActionRow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.draw.clip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.background
import com.greenaltambe.folium.ui.theme.togetherWith
import com.greenaltambe.folium.ui.theme.fadeOut
import com.greenaltambe.folium.ui.theme.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedContent
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.core.text.HtmlCompat
import com.greenaltambe.folium.data.parser.FileDetails
import com.greenaltambe.folium.ui.icons.Ph
import kotlin.math.roundToInt
import com.greenaltambe.folium.ui.library.ReadStatus
import com.greenaltambe.folium.ui.library.ShelvedBook
import com.greenaltambe.folium.ui.library.firstAuthor
import com.greenaltambe.folium.ui.reader.components.BouncyChip
import com.greenaltambe.folium.ui.reader.components.InfoBlock
import com.greenaltambe.folium.ui.reader.components.InfoLine
import com.greenaltambe.folium.ui.reader.components.ReaderSheet
import com.greenaltambe.folium.ui.reader.components.RowGroup
import java.util.Locale

/** Everything that can be done with one book. */
internal class BookActions(
    val open: (String) -> Unit,
    val setStatus: (ShelvedBook, ReadStatus) -> Unit,
    val editSeries: (String) -> Unit,
    val removeSeries: (ShelvedBook) -> Unit,
    val resetSeries: (ShelvedBook) -> Unit,
    val favourite: (ShelvedBook, Boolean) -> Unit,
    val collect: (String) -> Unit, // the collections sheet
    val openSeries: (String) -> Unit,
    val byAuthor: (String) -> Unit,
    val pick: (String) -> Unit,
    val setNames: (ShelvedBook, String?, String?) -> Unit,
    val startOver: (ShelvedBook) -> Unit,
    val remove: (ShelvedBook) -> Unit,
    val details: suspend (String) -> FileDetails,
    val cover: suspend (String) -> ByteArray?, // full size, from inside the file
    val covering: (Boolean) -> Unit, // whatever floats over the screen is to make way
)

private enum class BookPage(val title: String) {
    MENU("Book options"), DETAILS("Details"), EDIT("Edit book")
}

/** A book's own menu, from the three dots on its cover. */
@Composable
internal fun BookSheet(book: ShelvedBook?, actions: BookActions, onDismiss: () -> Unit) {
    // kept while the sheet slides away
    var last by remember { mutableStateOf(book) }
    if (book != null) last = book
    val shown = last ?: return
    // every book opens at the menu
    var page by remember { mutableStateOf(BookPage.MENU) }
    // back to the start when opened, not while it slides away
    LaunchedEffect(book?.book?.uri) {
        if (book != null) page = BookPage.MENU
    }

    // the whole cover, over everything
    var enlarged by remember(shown.book.uri, book == null) { mutableStateOf(false) }

    ReaderSheet(
        // the sheet sits above everything, so it makes way for the picture
        visible = book != null && !enlarged,
        onDismiss = onDismiss,
        heightFraction = 0.92f,
        header = {
            if (page != BookPage.MENU) {
                IconButton(onClick = { page = BookPage.MENU }) {
                    Icon(Ph.ArrowLeft, contentDescription = "Back to book options")
                }
            }
            SheetTitle(page.title)
        },
    ) {
        BackHandler(enabled = page != BookPage.MENU) { page = BookPage.MENU }
        AnimatedContent(
            targetState = page,
            transitionSpec = { fadeIn(tween(220, 60)) togetherWith fadeOut(tween(120)) },
            label = "page",
        ) { at ->
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
            ) {
                when (at) {
                    BookPage.MENU -> {
                        Summary(shown) { enlarged = true }
                        Menu(shown, actions, { page = it }, onDismiss)
                    }
                    BookPage.DETAILS -> Details(shown, actions)
                    BookPage.EDIT -> Edit(shown) { title, author ->
                        actions.setNames(shown, title, author)
                        page = BookPage.MENU
                    }
                }
            }
        }
    }
    // the reader's own viewer. The shelf keeps a small copy of the cover: the full one is
    // read from the book, and takes its place
    val full by produceState<ByteArray?>(null, shown.book.uri, enlarged) {
        if (enlarged) value = actions.cover(shown.book.uri)
    }
    LaunchedEffect(enlarged) { actions.covering(enlarged) }
    ReaderImageViewer(
        visible = enlarged,
        url = null,
        bookSession = null,
        background = MaterialTheme.colorScheme.surface,
        onDismiss = { enlarged = false },
        file = full ?: shown.book.coverPath,
    )
}

// the book itself, laid out as in the reader's sheet about it
@Composable
private fun Summary(shown: ShelvedBook, onCover: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Cover(
            shown.book,
            Modifier
                .width(120.dp)
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClickLabel = "Enlarge", role = Role.Image, onClick = onCover)
                .semantics { contentDescription = "Cover of ${shown.book.title}" },
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.semantics(mergeDescendants = true) { heading() },
        ) {
            val quiet = MaterialTheme.colorScheme.onSurfaceVariant
            Text(shown.book.title, style = MaterialTheme.typography.titleLarge)
            shown.series?.let { series ->
                val number = shown.seriesIndex?.let { " · book ${volume(it)}" }.orEmpty()
                Text(series + number, style = MaterialTheme.typography.bodyMedium)
            }
            Text(
                shown.book.author.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = quiet,
            )
            val read = shown.progressMark?.takeIf { shown.status == ReadStatus.READING }
            if (read != null) {
                Text(
                    "${(read * 100).roundToInt()}% read",
                    style = MaterialTheme.typography.bodyMedium,
                    color = quiet,
                )
                LinearProgressIndicator(
                    progress = { read },
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun Menu(
    shown: ShelvedBook,
    actions: BookActions,
    onPage: (BookPage) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var asking by remember { mutableStateOf<Ask?>(null) }
    // what is kept by the file's hash waits for it
    val known = shown.book.contentHash != null

    val open = when (shown.status) {
        ReadStatus.UNREAD -> "Read"
        ReadStatus.FINISHED -> "Read again"
        else -> "Continue reading"
    }
    FilledTonalButton(
        onClick = { onDismiss(); actions.open(shown.book.uri) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
    ) {
        Icon(Ph.BookOpen, contentDescription = null, Modifier.size(20.dp))
        Text(open, Modifier.padding(start = 8.dp))
    }

    RowGroup {
        ActionRow("Details", Ph.Info, trailing = Ph.CaretRight) { onPage(BookPage.DETAILS) }
        ActionRow("Share the file", Ph.ShareNetwork) { share(context, shown) }
        ActionRow("Select several", Ph.ListChecks) { actions.pick(shown.book.uri) }
    }

    if (known) RowGroup("Status") {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.cardInset(),
        ) {
            ReadStatus.entries.forEach { status ->
                val chosen = shown.status == status
                BouncyChip(
                    onClick = { actions.setStatus(shown, status) },
                    selected = chosen,
                    horizontalPadding = 16.dp,
                    minHeight = 48.dp,
                    modifier = Modifier.semantics { selected = chosen },
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            status.icon,
                            contentDescription = null,
                            Modifier.size(20.dp),
                        )
                        Text(status.label)
                    }
                }
            }
        }
    }

    if (known) RowGroup("Organise") {
        val favourite = shown.collections.any { it.id == FAVOURITES }
        ActionRow(
            if (favourite) "Remove from Favourites" else "Add to Favourites",
            if (favourite) Ph.BookmarkSimpleFill else Ph.BookmarkSimple,
        ) { actions.favourite(shown, !favourite) }
        ActionRow(
            "Collections", Ph.BookmarksSimple,
            shown.collections.joinToString { it.name }.ifEmpty { null }, Ph.CaretRight,
        ) { actions.collect(shown.book.uri) }
        ActionRow(
            if (shown.series == null) "Add to series" else "Change series or number",
            Ph.Bookmarks,
            trailing = Ph.CaretRight,
        ) { actions.editSeries(shown.book.uri) }
        shown.series?.let { series ->
            ActionRow("More in this series", Ph.Books, series, Ph.CaretRight) { actions.openSeries(series) }
            ActionRow("Remove from series", Ph.Minus) { actions.removeSeries(shown) }
        }
        if (shown.seriesByHand) {
            ActionRow("Use the file's series", Ph.ArrowCounterClockwise, "Undoes your series changes") {
                actions.resetSeries(shown)
            }
        }
        firstAuthor(shown.book.author)?.takeIf { it != "Unknown" }?.let { author ->
            ActionRow("More by this author", Ph.User, author, Ph.CaretRight) { actions.byAuthor(author) }
        }
        ActionRow("Edit title and author", Ph.PencilSimple, trailing = Ph.CaretRight) { onPage(BookPage.EDIT) }
    }

    if (known) RowGroup("Careful") {
        ActionRow("Start over", Ph.ArrowCounterClockwise, "Clears your place") {
            asking = Ask.START_OVER
        }
        ActionRow("Remove from library", Ph.Trash, "The file stays on your phone") {
            asking = Ask.REMOVE
        }
    }

    asking?.let { ask ->
        AlertDialog(
            onDismissRequest = { asking = null },
            title = { Text(ask.title) },
            text = { Text(ask.says) },
            confirmButton = {
                TextButton(onClick = {
                    asking = null
                    if (ask == Ask.START_OVER) actions.startOver(shown) else actions.remove(shown)
                    onDismiss()
                }) { Text(ask.yes) }
            },
            dismissButton = { TextButton(onClick = { asking = null }) { Text("Cancel") } },
        )
    }
}

private enum class Ask(val title: String, val says: String, val yes: String) {
    START_OVER(
        "Start this book over?",
        "Your place will be cleared. Bookmarks and highlights stay.",
        "Start over",
    ),
    REMOVE(
        "Remove from library?",
        "The file is not deleted. You can bring the book back from Settings.",
        "Remove",
    ),
}

@Composable
private fun Details(shown: ShelvedBook, actions: BookActions) {
    val context = LocalContext.current
    val book = shown.book
    val file by produceState<FileDetails?>(null, book.uri) { value = actions.details(book.uri) }
    val path = remember(book.uri) { readablePath(book.uri) }

    RowGroup("About") {
        InfoLine("Genre", book.genres?.lines()?.filter { it.isNotBlank() }?.joinToString(", "))
        InfoLine("Publisher", book.publisher)
        InfoLine("Published", book.year?.toString())
        InfoLine(
            "Language",
            book.language?.takeIf { it.isNotBlank() }
                ?.let { Locale.forLanguageTag(it).displayName },
        )
        InfoBlock(
            "Description",
            file?.description?.let {
                HtmlCompat.fromHtml(it, HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trim()
            } ?: if (file == null) "Reading…" else "The book has none.",
        )
    }
    RowGroup("File") {
        InfoBlock("Name", path.substringAfterLast('/'))
        InfoBlock("Folder", path.substringBeforeLast('/', ""))
        InfoLine("Size", Formatter.formatShortFileSize(context, book.sizeBytes))
    }
}

@Composable
private fun Edit(shown: ShelvedBook, onSave: (String?, String?) -> Unit) {
    var title by remember(shown.book.uri) { mutableStateOf(shown.book.title) }
    var author by remember(shown.book.uri) { mutableStateOf(shown.book.author.orEmpty()) }

    NameCard("Title", title, { title = it }, lines = 3)
    NameCard("Author", author, { author = it }, lines = 2)
    NameButtons(
        enabled = title.isNotBlank(),
        onSave = { onSave(title.trim(), author.trim().ifEmpty { null }) },
        resetLabel = "Use the file's own",
        onReset = { onSave(null, null) },
    )
}

// the file itself, lent to whichever app is chosen
private fun share(context: android.content.Context, shown: ShelvedBook) {
    val uri = shown.book.uri.toUri()
    val send = Intent(Intent.ACTION_SEND)
        .setType("application/epub+zip")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(shown.book.title, uri)
    runCatching { context.startActivity(Intent.createChooser(send, null)) }
}

// "primary:Books/Name.epub" is how the phone's file picker names a file
private fun readablePath(uri: String): String {
    val parsed = Uri.parse(uri)
    val id = runCatching { DocumentsContract.getDocumentId(parsed) }.getOrNull()
    return (id ?: parsed.lastPathSegment.orEmpty()).substringAfter(':')
}
