package com.greenaltambe.folium.ui.reader.components

import androidx.compose.ui.text.input.KeyboardType
import com.greenaltambe.folium.data.dictionary.WORD
import com.greenaltambe.folium.data.dictionary.WebDictionary
import com.greenaltambe.folium.data.dictionary.webPattern
import android.app.SearchManager
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.ConnectivityManager
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import com.greenaltambe.folium.ui.theme.animateContentSize
import com.greenaltambe.folium.ui.theme.animateDpAsState
import com.greenaltambe.folium.ui.theme.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import com.greenaltambe.folium.ui.theme.scaleIn
import com.greenaltambe.folium.ui.theme.scaleOut
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.greenaltambe.folium.FoliumApplication
import com.greenaltambe.folium.data.dictionary.Dictionary
import com.greenaltambe.folium.data.dictionary.DictionaryRepository
import com.greenaltambe.folium.data.dictionary.Download
import com.greenaltambe.folium.data.dictionary.DownloadableDictionary
import com.greenaltambe.folium.data.dictionary.OnlineSource
import com.greenaltambe.folium.data.dictionary.cleanWord
import com.greenaltambe.folium.data.dictionary.englishDictionary
import com.greenaltambe.folium.data.dictionary.freeDictCatalogue
import com.greenaltambe.folium.data.dictionary.lookupOnline
import com.greenaltambe.folium.data.dictionary.shortened
import com.greenaltambe.folium.ui.icons.Ph
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
private fun rememberDictionaries(): DictionaryRepository {
    val context = LocalContext.current
    return remember { (context.applicationContext as FoliumApplication).container.dictionaryRepository }
}

// what one tab has to show
private sealed interface Answer {
    data object Loading : Answer
    data class Found(val entries: List<Pair<String, AnnotatedString>>) : Answer
    data class Problem(val message: String) : Answer
}

// links and styling blocks in the source would lead nowhere here
private fun readable(html: String) = AnnotatedString.fromHtml(
    html.replace(Regex("<style[^>]*>.*?</style>", RegexOption.DOT_MATCHES_ALL), "")
        .replace(Regex("</?a(\\s[^>]*)?>"), "")
)

/** The meaning of a word the reader selected: a card for each dictionary. */
@Composable
internal fun ReaderDictionaryPopup(
    visible: Boolean,
    word: String,
    language: String,
    onDismiss: () -> Unit,
    onSearchBook: ((String) -> Unit)? = null, // null outside a book
    // what a dictionary has for [word], with its place in the reader's order: the lower the better
    onMeaning: (word: String, meaning: String, place: Int) -> Unit = { _, _, _ -> },
    onKeep: ((meaning: String) -> Unit)? = null, // offers each meaning, to be saved
) {
    val repository = rememberDictionaries()
    val context = LocalContext.current
    val installed by repository.installed.collectAsStateWithLifecycle()
    val online by repository.online.collectAsStateWithLifecycle()
    val speak = rememberSpeaker(language)
    val hidden by repository.hidden.collectAsStateWithLifecycle()

    // the words looked up one from another, so there is a way back
    var trail by remember(word, visible) { mutableStateOf(listOf(word)) }
    val current = trail.last()
    var typed by remember(current) { mutableStateOf<String?>(null) } // while the word is edited
    fun lookUpInstead(text: String) {
        val wanted = cleanWord(text)
        if (wanted.isNotEmpty() && wanted != current) trail = trail + wanted
    }

    ReaderSheet(
        visible = visible,
        onDismiss = onDismiss,
        heightFraction = 0.65f,
        header = {
            if (trail.size > 1) {
                IconButton(onClick = { trail = trail.dropLast(1) }) {
                    Icon(Ph.ArrowLeft, "Back to ${trail[trail.size - 2]}")
                }
            }
            val edited = typed
            if (edited == null) {
                IconButton(onClick = { speak(current) }) {
                    Icon(Ph.SpeakerHigh, contentDescription = "Say the word")
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClickLabel = "Change the word") { typed = current }
                        .padding(8.dp),
                ) {
                    Text(
                        text = current,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Icon(Ph.PencilSimple, contentDescription = null, Modifier.size(18.dp))
                }
            } else {
                val focus = remember { FocusRequester() }
                LaunchedEffect(Unit) { focus.requestFocus() }
                OutlinedTextField(
                    value = edited,
                    onValueChange = { typed = it },
                    singleLine = true,
                    shape = CircleShape,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            lookUpInstead(edited)
                            typed = null
                        }
                    ),
                    trailingIcon = {
                        IconButton(onClick = { typed = null }) {
                            Icon(Ph.X, contentDescription = "Keep the word")
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focus),
                )
            }
        },
    ) {
        var managing by remember(word) { mutableStateOf(false) }
        var adding by remember(word) { mutableStateOf(false) }
        BackHandler(enabled = managing) { if (adding) adding = false else managing = false }
        var scale by remember { mutableFloatStateOf(repository.textScale) }
        fun resize(by: Float) {
            scale = (scale + by).coerceIn(0.85f, 1.9f)
            repository.textScale = scale
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            if (managing) {
                TextButton(onClick = { if (adding) adding = false else managing = false }) {
                    Icon(Ph.ArrowLeft, contentDescription = null)
                    Text(
                        if (adding) "Your dictionaries" else "Back to the meaning",
                        Modifier.padding(start = 8.dp),
                    )
                }
                DictionarySettings(adding, onAdd = { adding = true })
                return@Column
            }

            Stepper(
                Ph.TextAa, "Text size", "${(scale * 100).roundToInt()}%",
                scale.toDouble(),
                onDecrease = { resize(-0.15f) },
                onIncrease = { resize(0.15f) },
                onReset = { resize(1f - scale) },
            )

            val order by repository.order.collectAsStateWithLifecycle()
            val shown = installed.filter { it.id !in hidden }
            sourcesInOrder(shown, online, order).forEachIndexed { place, entry ->
                key(current, entry.key) {
                    val source = entry.online
                    DictionaryCard(
                        entry.name,
                        online = source != null,
                        visible,
                        // the encyclopedia and the like wait to be asked for
                        open = source == null || source == OnlineSource.WIKTIONARY,
                        scale,
                        onWord = ::lookUpInstead,
                        onFound = { if (current == word) onMeaning(word, it, place) },
                        onKeep = onKeep,
                    ) {
                        if (source == null) repository.lookup(entry.key, current)
                        else {
                            if (source == OnlineSource.MERRIAM_WEBSTER) {
                                check(repository.merriamKey.isNotEmpty()) {
                                    "Add your free key under Manage dictionaries."
                                }
                            }
                            lookupOnline(
                                source, current, language, repository.merriamKey,
                                repository.translateTo,
                            )
                        }
                    }
                }
            }
            if (shown.isEmpty() && online.isEmpty()) {
                Text("No dictionaries yet. Add one, or switch an online one on.")
            }

            Text(
                text = "Tap a word in a meaning to look it up, or tap the word at the top to change it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (onSearchBook != null) {
                LinkRow("Search in this book", Ph.MagnifyingGlass) { onSearchBook(current) }
            }
            fun open(intent: Intent) {
                runCatching { context.startActivity(intent) }.onFailure {
                    Toast.makeText(context, "No app can open this", Toast.LENGTH_SHORT).show()
                }
            }
            val web by repository.web.collectAsStateWithLifecycle()
            web.forEach { site ->
                LinkRow("Open in ${site.name}", Ph.ArrowSquareOut) {
                    val address = site.pattern.replace(WORD, Uri.encode(current))
                    open(Intent(Intent.ACTION_VIEW, Uri.parse(address)))
                }
            }
            LinkRow("Search the web", Ph.Globe) {
                open(Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, "define $current"))
            }
            LinkRow("Manage dictionaries", Ph.SlidersHorizontal) { managing = true }
        }
    }
}

// one dictionary's answer; it is looked up once the card is open
@Composable
private fun DictionaryCard(
    name: String,
    online: Boolean,
    visible: Boolean,
    open: Boolean,
    scale: Float,
    onWord: (String) -> Unit,
    onFound: (String) -> Unit,
    onKeep: ((String) -> Unit)?,
    lookUp: suspend () -> List<Pair<String, String>>,
) {
    var expanded by remember { mutableStateOf(open) }
    var answer by remember { mutableStateOf<Answer>(Answer.Loading) }
    LaunchedEffect(expanded, visible) {
        if (!expanded || !visible || answer is Answer.Found) return@LaunchedEffect
        answer = Answer.Loading
        answer = try {
            Answer.Found(lookUp().map { it.first to readable(it.second) }).also { found ->
                found.entries.firstOrNull()?.let { onFound(shortened(it.second.text.trim())) }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: IllegalStateException) {
            Answer.Problem(error.message.orEmpty())
        } catch (error: Exception) {
            android.util.Log.w("Dictionary", "Lookup failed: $name", error)
            Answer.Problem("Couldn't get this. Check your connection.")
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.animateContentSize()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = if (expanded) "Close" else "Open") {
                        expanded = !expanded
                    }
                    .semantics {
                        heading()
                        stateDescription = if (expanded) "Open" else "Closed"
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.titleMedium)
                    // said in words, not by colour or an icon alone
                    Text(
                        text = when {
                            !online -> "On this phone"
                            expanded -> "Online"
                            else -> "Online · tap to look up"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    if (expanded) Ph.CaretUp else Ph.CaretDown,
                    contentDescription = null,
                )
            }
            if (expanded) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                ) {
                    when (val shown = answer) {
                        Answer.Loading -> CircularProgressIndicator(
                            Modifier.align(Alignment.CenterHorizontally)
                        )

                        is Answer.Problem -> Text(shown.message)
                        is Answer.Found -> if (shown.entries.isEmpty()) {
                            Text("Not found here.")
                        } else {
                            SelectionContainer {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    shown.entries.forEach { (title, meaning) ->
                                        Column {
                                            val heading = MaterialTheme.typography.titleSmall
                                            val body = MaterialTheme.typography.bodyLarge
                                            Text(
                                                text = title,
                                                style = heading,
                                                fontSize = heading.fontSize * scale,
                                                lineHeight = heading.lineHeight * scale,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.semantics { heading() },
                                            )
                                            TappableText(
                                                onWord = onWord,
                                                text = meaning,
                                                style = body,
                                                fontSize = body.fontSize * scale,
                                                lineHeight = body.fontSize * scale * 1.5f,
                                            )
                                            if (onKeep != null) ActionRow(
                                                "Use this meaning", Ph.Check,
                                                onClick = { onKeep(shortened(meaning.text.trim())) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// meanings whose words can each be looked up by tapping them
@Composable
private fun TappableText(
    text: AnnotatedString,
    style: TextStyle,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    onWord: (String) -> Unit,
) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val latestOnWord by rememberUpdatedState(onWord)
    Text(
        text = text,
        style = style,
        fontSize = fontSize,
        lineHeight = lineHeight,
        onTextLayout = { layout = it },
        // not a link each: a screen reader would have to step through every word
        modifier = Modifier.pointerInput(text) {
            detectTapGestures { position ->
                val at = layout?.getOffsetForPosition(position) ?: return@detectTapGestures
                wordAt(text.text, at)?.let(latestOnWord)
            }
        },
    )
}

// the word around [at], or null if that is not in one
private fun wordAt(text: String, at: Int): String? {
    fun part(char: Char) = char.isLetter() || char == '\'' || char == '’' || char == '-'
    var start = at.coerceIn(0, text.length)
    var end = start
    while (start > 0 && part(text[start - 1])) start--
    while (end < text.length && part(text[end])) end++
    return text.substring(start, end).takeIf { word -> word.count { it.isLetter() } > 1 }
}

@Composable
private fun LinkRow(label: String, icon: ImageVector, onClick: () -> Unit) {
    ActionRow(label, icon, trailing = Ph.CaretRight, onClick = onClick)
}

// the same kind of line as in the other settings: a picture, what it is, and what tapping does
@Composable
internal fun ActionRow(
    title: String,
    icon: ImageVector?,
    detail: String? = null,
    trailing: ImageVector? = null,
    action: String? = null, // said by a screen reader: "double tap to …"
    enabled: Boolean = true,
    progress: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val indication = LocalIndication.current
    BouncyRow(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        action = {
            clickable(it, indication, enabled, onClickLabel = action, role = Role.Button, onClick = onClick)
        },
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (detail != null) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            progress?.invoke()
        }
        if (trailing != null) {
            Icon(
                trailing,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = if (enabled) 1f else 0.35f),
            )
        }
    }
}

// reads a word out with the phone's own voice
@Composable
internal fun rememberSpeaker(language: String): (String) -> Unit {
    val context = LocalContext.current
    var ready by remember { mutableStateOf(false) }
    val speech = remember { TextToSpeech(context) { ready = it == TextToSpeech.SUCCESS } }
    DisposableEffect(speech) { onDispose { speech.shutdown() } }
    val scope = rememberCoroutineScope()
    val saying = remember { arrayOfNulls<Job>(1) }
    return { word ->
        if (!ready) {
            Toast.makeText(context, "No voice is ready", Toast.LENGTH_SHORT).show()
        } else {
            speech.useBookLanguage(language)
            saying[0]?.cancel()
            speech.stop()
            saying[0] = scope.launch {
                // the sound output takes a moment to wake, which would cut off the start of
                // the word, so silence is played first and goes on under it
                val quiet = silence()
                try {
                    quiet.play()
                    delay(WAKE)
                    speech.speak(word, TextToSpeech.QUEUE_FLUSH, null, "word")
                    delay(SILENCE - WAKE)
                } finally {
                    quiet.release()
                }
            }
        }
    }
}

private const val WAKE = 500L // ms of silence ahead of a word
private const val SILENCE = 1500L // ms it lasts in all
private const val RATE = 22050

private fun silence(): AudioTrack {
    val samples = ShortArray((RATE * SILENCE / 1000).toInt())
    return AudioTrack.Builder()
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        .setAudioFormat(
            AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(RATE)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
        )
        .setTransferMode(AudioTrack.MODE_STATIC)
        .setBufferSizeInBytes(samples.size * 2)
        .build()
        .apply { write(samples, 0, samples.size) }
}

// a dictionary that is in use: an installed one, or an online one switched on
private class Source(val key: String, val name: String, val online: OnlineSource?)

private fun sourcesInOrder(
    installed: List<Dictionary>,
    online: List<OnlineSource>,
    order: List<String>,
): List<Source> {
    // until moved: the ones on the phone, then the online ones
    val all = installed.map { Source(it.id, it.name, null) } +
            online.map { Source(it.name, it.label, it) }
    return all.sortedBy { order.indexOf(it.key).takeIf { at -> at >= 0 } ?: Int.MAX_VALUE }
}

/** Adding and removing offline dictionaries, and switching the online ones. */
@Composable
internal fun DictionarySettings(adding: Boolean, onAdd: () -> Unit) {
    CompositionLocalProvider(LocalCardGroups provides true) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { DictionaryPages(adding, onAdd) }
    }
}

/** For the settings list: which one answers first, and how many more there are. */
@Composable
internal fun dictionarySummary(): String {
    val repository = rememberDictionaries()
    val installed by repository.installed.collectAsStateWithLifecycle()
    val online by repository.online.collectAsStateWithLifecycle()
    val hidden by repository.hidden.collectAsStateWithLifecycle()
    val order by repository.order.collectAsStateWithLifecycle()
    val on = sourcesInOrder(installed.filter { it.id !in hidden }, online.toList(), order)
    return when (on.size) {
        0 -> "None switched on"
        1 -> on.first().name
        else -> "${on.first().name} and ${on.size - 1} more"
    }
}

@Composable
private fun DictionaryPages(more: Boolean, onAdd: () -> Unit) {
    val repository = rememberDictionaries()
    val context = LocalContext.current
    val installed by repository.installed.collectAsStateWithLifecycle()
    val online by repository.online.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var importing by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        if (it.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            importing = true
            val added = repository.import(it)
            importing = false
            val message = if (added == 0) "No dictionary found in what you picked"
            else "Added $added"
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }

    var removing by remember { mutableStateOf<Dictionary?>(null) }
    removing?.let { dictionary ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Remove this dictionary?") },
            text = { Text("${dictionary.name} will have to be added again to use it.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { repository.delete(dictionary) }
                    removing = null
                }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Keep") } },
        )
    }

    val hidden by repository.hidden.collectAsStateWithLifecycle()
    val onLongPress by repository.defineOnLongPress.collectAsStateWithLifecycle()
    if (!more) {
        val order by repository.order.collectAsStateWithLifecycle()
        // every online one is listed, on or off, so a switch never makes a row vanish
        val sources = sourcesInOrder(installed, OnlineSource.entries.toList(), order)
        RowGroup {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp),
            ) {
                Text(
                    text = "My dictionaries",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() },
                )
                // the same round, shape-changing button as the sheet's close button
                FilledTonalIconButton(onClick = onAdd, shapes = IconButtonDefaults.shapes()) {
                    Icon(Ph.Plus, contentDescription = "Add dictionaries")
                }
            }
            Text(
                text = "Drag a handle to reorder; the top one answers first. " +
                        "Online ones receive the word you look up.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
            )
            DragList(
                items = sources.map { it.key to it.name },
                onOrder = { repository.setOrder(it) },
                detail = { itemKey ->
                    when (OnlineSource.entries.firstOrNull { it.name == itemKey }) {
                        null -> "On this phone, works offline"
                        OnlineSource.WIKTIONARY -> "Online · word meanings"
                        OnlineSource.WIKIPEDIA -> "Online · encyclopedia"
                        OnlineSource.MERRIAM_WEBSTER -> "Online · needs your own key"
                        OnlineSource.URBAN -> "Online · slang, often crude"
                        OnlineSource.TRANSLATION -> "Online · into another language"
                    }
                },
                handleFirst = true,
            ) { itemKey ->
                val dictionary = installed.firstOrNull { it.id == itemKey }
                val source = OnlineSource.entries.firstOrNull { it.name == itemKey }
                val name = dictionary?.name ?: source?.label.orEmpty()
                val on = if (dictionary != null) itemKey !in hidden else source in online
                val turn = { wanted: Boolean ->
                    if (dictionary != null) repository.setShown(itemKey, wanted)
                    else if (source != null) repository.setOnline(source, wanted)
                }
                // the same switch as everywhere else in the settings
                Switch(
                    checked = on,
                    onCheckedChange = { turn(it) },
                    thumbContent = {
                        AnimatedVisibility(on, enter = scaleIn(initialScale = 0.9f), exit = scaleOut(targetScale = 0.9f)) {
                            Icon(Ph.Check, contentDescription = null, Modifier.size(16.dp))
                        }
                    },
                    modifier = Modifier.semantics { contentDescription = "Use $name" },
                )

                var menu by remember { mutableStateOf(false) }
                val at = sources.indexOfFirst { it.key == itemKey }
                fun moveTo(to: Int) {
                    val keys = sources.map { it.key }.toMutableList()
                    keys.add(to, keys.removeAt(at))
                    repository.setOrder(keys)
                }
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(
                            Ph.DotsThreeVerticalBold,
                            contentDescription = "More for $name",
                            tint = MaterialTheme.colorScheme.outline,
                        )
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        @Composable
                        fun item(label: String, action: () -> Unit) = DropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                menu = false
                                action()
                            },
                        )
                        item(if (on) "Turn off" else "Turn on") { turn(!on) }
                        if (at > 0) item("Move up") { moveTo(at - 1) }
                        if (at < sources.lastIndex) item("Move down") { moveTo(at + 1) }
                        if (dictionary != null) item("Remove…") { removing = dictionary }
                    }
                }
            }
        }

        // what the ones that are on still need to know
        if (OnlineSource.TRANSLATION in online) {
            var target by remember { mutableStateOf(repository.translateTo) }
            RowGroup {
                MenuRow(
                    label = "Translate into",
                    options = (translationLanguages + target).distinct(),
                    selected = target,
                    name = { Locale(it).getDisplayLanguage(Locale.ENGLISH) },
                ) {
                    target = it
                    repository.translateTo = it
                }
            }
        }
        if (OnlineSource.MERRIAM_WEBSTER in online) {
            var key by remember { mutableStateOf(repository.merriamKey) }
            RowGroup {
                OutlinedTextField(
                    value = key,
                    onValueChange = {
                        key = it
                        repository.merriamKey = it
                    },
                    label = { Text("Merriam-Webster key") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .cardInset(),
                )
                Text(
                    text = "Free for personal use: register at dictionaryapi.com and ask for the " +
                            "Collegiate Dictionary.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.cardInset(),
                )
            }
        }

        WebDictionaries(repository)

        RowGroup {
            SwitchRow("Define when I long-press a word", onLongPress) {
                repository.setDefineOnLongPress(it)
            }
        }
        return
    }

    FreeDictionaries(repository)

    RowGroup("From your files") {
        ActionRow(
            title = if (importing) "Adding…" else "Add from a file",
            icon = Ph.Plus,
            detail = "StarDict format: the zipped download, or all its files together",
            enabled = !importing,
        ) { picker.launch(arrayOf("*/*")) }
    }
}

// the sites a word can be looked up on, in the reader's own browser
@Composable
private fun WebDictionaries(repository: DictionaryRepository) {
    val web by repository.web.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    var going by remember { mutableStateOf<WebDictionary?>(null) }

    RowGroup("Web dictionaries") {
        web.forEach { site ->
            ActionRow(
                title = site.name,
                icon = Ph.Globe,
                detail = site.pattern.substringAfter("://"),
                trailing = Ph.Trash,
                action = "Remove",
            ) { going = site }
        }
        ActionRow(
            title = "Add a web dictionary",
            icon = Ph.Plus,
            detail = "Any site that takes the word in its address",
        ) { adding = true }
    }

    going?.let { site ->
        AlertDialog(
            onDismissRequest = { going = null },
            title = { Text("Remove ${site.name}?") },
            confirmButton = {
                TextButton({
                    repository.setWeb(web - site)
                    going = null
                }) { Text("Remove") }
            },
            dismissButton = { TextButton({ going = null }) { Text("Cancel") } },
        )
    }

    if (adding) {
        var name by remember { mutableStateOf("") }
        var address by remember { mutableStateOf("") }
        val pattern = webPattern(address)
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("Add a web dictionary") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Search for a word on the site, copy the page's address, and put %s " +
                                "where the word is."
                    )
                    OutlinedTextField(
                        value = name, onValueChange = { name = it },
                        label = { Text("Name") }, singleLine = true,
                    )
                    OutlinedTextField(
                        value = address, onValueChange = { address = it },
                        label = { Text("Address") },
                        placeholder = { Text("example.com/search?q=%s") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri, autoCorrectEnabled = false,
                        ),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        repository.setWeb(web + WebDictionary(name.trim(), pattern!!))
                        adding = false
                    },
                    enabled = name.isNotBlank() && pattern != null,
                ) { Text("Add") }
            },
            dismissButton = { TextButton({ adding = false }) { Text("Cancel") } },
        )
    }
}

// dictionaries that can be fetched from here: the English one, and FreeDict's for other languages
@Composable
private fun FreeDictionaries(repository: DictionaryRepository) {
    val download by repository.downloading.collectAsStateWithLifecycle()
    var catalogue by remember { mutableStateOf<List<DownloadableDictionary>?>(null) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    SettingsGroup("Get free dictionaries", Ph.DownloadSimple) {
        DownloadRow(englishDictionary, download, repository)

        val all = catalogue
        if (all == null) {
            ActionRow(
                title = if (loading) "Getting the list…" else "Other languages",
                icon = Ph.Globe,
                detail = if (failed) "Couldn't get the list. Check your connection."
                else "Two-language dictionaries from FreeDict",
                trailing = Ph.CaretRight,
                enabled = !loading,
            ) {
                scope.launch {
                    loading = true
                    failed = false
                    try {
                        catalogue = freeDictCatalogue()
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        failed = true
                    }
                    loading = false
                }
            }
        } else {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("German, Hindi…") },
                leadingIcon = { Icon(Ph.MagnifyingGlass, contentDescription = "Find a language") },
                singleLine = true,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .cardInset(),
            )
            // from English to begin with
            val matches = all.filter {
                if (search.isBlank()) it.from == "eng"
                else it.name.contains(search.trim(), ignoreCase = true)
            }
            matches.take(MOST_LISTED).forEach { DownloadRow(it, download, repository) }
            val note = when {
                matches.isEmpty() -> "Nothing for that language."
                matches.size > MOST_LISTED ->
                    "${matches.size - MOST_LISTED} more: type a language to narrow them down."

                else -> null
            }
            note?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.cardInset(),
                )
            }
        }
    }
}

private const val MOST_LISTED = 12

private val translationLanguages =
    listOf("en", "es", "fr", "de", "it", "pt", "ru", "zh", "ja", "ko", "ar", "hi", "bn", "mr", "ta", "te", "ur", "tr", "id")

// one line: tap to download, or to cancel while it is coming down
@Composable
private fun DownloadRow(
    dictionary: DownloadableDictionary,
    download: Download?,
    repository: DictionaryRepository,
) {
    val mine = download?.takeIf { it.address == dictionary.address }
    val running = mine != null && !mine.failed
    val installed by repository.installed.collectAsStateWithLifecycle()
    val here = !running && installed.any { it.id == dictionary.id }
    val unpacking = running && mine?.done == null
    val context = LocalContext.current
    var asking by remember { mutableStateOf(false) }
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text("Download over mobile data?") },
            text = { Text("${dictionary.name} is ${size(dictionary.bytes)}, and your connection may be charged for.") },
            confirmButton = {
                TextButton(onClick = {
                    asking = false
                    repository.download(dictionary)
                }) { Text("Download") }
            },
            dismissButton = { TextButton(onClick = { asking = false }) { Text("Wait for Wi-Fi") } },
        )
    }

    ActionRow(
        title = dictionary.name,
        icon = Ph.Globe,
        detail = when {
            here -> "Downloaded · ${dictionary.source}"
            mine == null -> "${size(dictionary.bytes)} · ${dictionary.source}"
            mine.failed -> "Didn't work. Tap to try again."
            mine.done == null -> "Unpacking…"
            else -> "Downloading ${(mine.done * 100).toInt()}% · tap to cancel"
        },
        trailing = when {
            running -> Ph.X
            here -> Ph.Check
            else -> Ph.DownloadSimple
        },
        action = if (running) "Cancel" else if (here) null else "Download",
        // one at a time
        enabled = !here && !unpacking && (download == null || download.failed || mine != null),
        progress = if (!running) null else {
            {
                val done = mine?.done
                val width = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                if (done == null) LinearProgressIndicator(width)
                else LinearProgressIndicator({ done }, width)
            }
        },
    ) {
        val network = context.getSystemService(ConnectivityManager::class.java)
        if (running) repository.cancelDownload()
        // small ones are not worth asking about
        else if (network?.isActiveNetworkMetered == true && dictionary.bytes > 5_000_000) asking = true
        else repository.download(dictionary)
    }
}

private fun size(bytes: Long) =
    if (bytes >= 1_000_000) "${bytes / 1_000_000} MB" else "${maxOf(1, bytes / 1_000)} KB"

/**
 * A list put in order by dragging its handles. Items are (key, name).
 *
 * @param onOrder given all the keys in their new order
 */
@Composable
internal fun DragList(
    items: List<Pair<String, String>>,
    onOrder: (List<String>) -> Unit,
    detail: (key: String) -> String? = { null },
    handleFirst: Boolean = false, // handles at the start, and a line between the rows
    leading: @Composable (key: String) -> Unit = {}, // beside the name, before it
    trailing: @Composable (key: String) -> Unit = {},
) {
    val latestItems by rememberUpdatedState(items)
    fun move(from: Int, to: Int) {
        val keys = latestItems.map { it.first }.toMutableList()
        keys.add(to, keys.removeAt(from))
        onOrder(keys)
    }

    // the row in hand follows the finger, and the rows it passes step out of its way
    var held by remember { mutableStateOf<String?>(null) }
    var moved by remember { mutableFloatStateOf(0f) } // how far the finger has taken it
    var step by remember { mutableFloatStateOf(0f) } // from one row to the next
    val inCard = LocalInCard.current
    val between = if (inCard) 0.dp else 8.dp
    val gap = with(LocalDensity.current) { between.toPx() }
    val from = items.indexOfFirst { it.first == held }
    val to = if (from < 0 || step == 0f) from
    else (from + (moved / step).roundToInt()).coerceIn(items.indices)
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(to) {
        if (held != null) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    Column(verticalArrangement = Arrangement.spacedBy(between)) {
        items.forEachIndexed { index, (itemKey, name) ->
            key(itemKey) {
                val inHand = itemKey == held
                // the drag is watched from a block that outlives this pass, so it reads these
                val latestIndex by rememberUpdatedState(index)
                val latestTo by rememberUpdatedState(to)
                val aside by animateFloatAsState(
                    targetValue = when {
                        from < 0 || inHand -> 0f
                        index in (from + 1)..to -> -step
                        index in to..<from -> step
                        else -> 0f
                    },
                    // once dropped, the list itself has the new order: nothing left to glide
                    animationSpec = if (held == null) snap() else spring(),
                    label = "aside",
                )
                val lift by animateDpAsState(if (inHand) 8.dp else 0.dp, label = "lift")

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    // solid, so a lifted row hides the ones it passes
                    color = if (inCard && !inHand) MaterialTheme.colorScheme.surfaceContainerHigh
                    else MaterialTheme.colorScheme.surfaceContainerHighest,
                    shadowElevation = lift,
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (inHand) 1f else 0f)
                        .onSizeChanged { step = it.height + gap }
                        .graphicsLayer {
                            translationY = if (inHand) {
                                // no further than the ends of the list
                                moved.coerceIn(-latestIndex * step, (items.lastIndex - latestIndex) * step)
                            } else aside
                        }
                        // without dragging, a screen reader offers these instead
                        .semantics(mergeDescendants = true) {
                            customActions = listOfNotNull(
                                CustomAccessibilityAction("Move up") {
                                    move(index, index - 1)
                                    true
                                }.takeIf { index > 0 },
                                CustomAccessibilityAction("Move down") {
                                    move(index, index + 1)
                                    true
                                }.takeIf { index < items.lastIndex },
                            )
                        },
                ) {
                    // dragging starts at the handle only, so the sheet can still be scrolled
                    val handle: @Composable () -> Unit = {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(if (handleFirst) 48.dp else 56.dp)
                                .pointerInput(itemKey, items.size) {
                                    detectDragGestures(
                                        onDragStart = {
                                            moved = 0f
                                            held = itemKey
                                        },
                                        onDragEnd = {
                                            val target = latestTo
                                            if (target >= 0 && target != latestIndex) {
                                                move(latestIndex, target)
                                            }
                                            held = null
                                        },
                                        onDragCancel = { held = null },
                                    ) { change, amount ->
                                        change.consume()
                                        moved += amount.y
                                    }
                                },
                        ) {
                            Icon(
                                if (handleFirst) Ph.DotsSixVertical
                                else Ph.Equals,
                                contentDescription = "Drag to reorder",
                                // quieter than the words beside it
                                tint = MaterialTheme.colorScheme.outline,
                            )
                        }
                    }
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = if (handleFirst) 0.dp else 16.dp),
                        ) {
                            if (handleFirst) handle()
                            leading(itemKey)
                            Column(
                                Modifier
                                    .weight(1f)
                                    .padding(vertical = 12.dp)
                            ) {
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (handleFirst) FontWeight.SemiBold else null,
                                )
                                detail(itemKey)?.let {
                                    Text(
                                        text = it,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            trailing(itemKey)
                            if (!handleFirst) handle()
                        }
                        if (handleFirst && index < items.lastIndex) {
                            HorizontalDivider(Modifier.padding(horizontal = 12.dp))
                        }
                    }
                }
            }
        }
    }
}
