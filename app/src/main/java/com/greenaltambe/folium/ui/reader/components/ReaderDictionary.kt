package com.greenaltambe.folium.ui.reader.components

import com.greenaltambe.folium.data.dictionary.cleanWord
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.material3.Switch
import androidx.compose.material.icons.filled.Edit
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.gestures.detectTapGestures
import android.net.ConnectivityManager
import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.foundation.background
import androidx.compose.material.icons.filled.Check
import kotlin.math.roundToInt
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.LocalIndication
import com.greenaltambe.folium.data.dictionary.Dictionary
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.material3.AlertDialog
import com.greenaltambe.folium.data.dictionary.freeDictCatalogue
import com.greenaltambe.folium.data.dictionary.englishDictionary
import com.greenaltambe.folium.data.dictionary.DownloadableDictionary
import com.greenaltambe.folium.data.dictionary.Download
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import android.net.Uri
import android.speech.tts.TextToSpeech
import java.util.Locale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.material3.Surface
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.animation.animateContentSize
import android.app.SearchManager
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.greenaltambe.folium.FoliumApplication
import com.greenaltambe.folium.data.dictionary.DictionaryRepository
import com.greenaltambe.folium.data.dictionary.OnlineSource
import com.greenaltambe.folium.data.dictionary.lookupOnline
import kotlinx.coroutines.CancellationException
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
    onSearchBook: (String) -> Unit,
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
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to ${trail[trail.size - 2]}")
                }
            }
            val edited = typed
            if (edited == null) {
                IconButton(onClick = { speak(current) }) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Say the word")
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
                    Icon(Icons.Default.Edit, contentDescription = null, Modifier.size(18.dp))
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
                            Icon(Icons.Default.Close, contentDescription = "Keep the word")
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
                TextButton(onClick = { managing = false }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    Text("Back to the meaning", Modifier.padding(start = 8.dp))
                }
                DictionarySettings()
                return@Column
            }

            Stepper(
                Icons.Default.FormatSize, "Text size", "${(scale * 100).roundToInt()}%",
                scale.toDouble(),
                onDecrease = { resize(-0.15f) },
                onIncrease = { resize(0.15f) },
                onReset = { resize(1f - scale) },
            )

            val order by repository.order.collectAsStateWithLifecycle()
            val shown = installed.filter { it.id !in hidden }
            sourcesInOrder(shown, online, order).forEach { entry ->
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
            LinkRow("Search in this book", Icons.Default.Search) { onSearchBook(current) }
            fun open(intent: Intent) {
                runCatching { context.startActivity(intent) }.onFailure {
                    Toast.makeText(context, "No app can open this", Toast.LENGTH_SHORT).show()
                }
            }
            // Oxford offers no free way to show its meanings here
            LinkRow("Open in Oxford Learner's", Icons.AutoMirrored.Filled.OpenInNew) {
                val address = "https://www.oxfordlearnersdictionaries.com/search/english/?q=" +
                        Uri.encode(current)
                open(Intent(Intent.ACTION_VIEW, Uri.parse(address)))
            }
            LinkRow("Search the web", Icons.Default.Language) {
                open(Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, "define $current"))
            }
            LinkRow("Manage dictionaries", Icons.Default.Tune) { managing = true }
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
    lookUp: suspend () -> List<Pair<String, String>>,
) {
    var expanded by remember { mutableStateOf(open) }
    var answer by remember { mutableStateOf<Answer>(Answer.Loading) }
    LaunchedEffect(expanded, visible) {
        if (!expanded || !visible || answer is Answer.Found) return@LaunchedEffect
        answer = Answer.Loading
        answer = try {
            Answer.Found(lookUp().map { it.first to readable(it.second) })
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
                    if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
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
    ActionRow(label, icon, trailing = Icons.AutoMirrored.Filled.KeyboardArrowRight, onClick = onClick)
}

// the same springy line as in the other settings: a picture, what it is, and what tapping does
@Composable
private fun ActionRow(
    title: String,
    icon: ImageVector,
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
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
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
private fun rememberSpeaker(language: String): (String) -> Unit {
    val context = LocalContext.current
    var ready by remember { mutableStateOf(false) }
    val speech = remember { TextToSpeech(context) { ready = it == TextToSpeech.SUCCESS } }
    DisposableEffect(speech) { onDispose { speech.shutdown() } }
    return { word ->
        if (!ready) {
            Toast.makeText(context, "No voice is ready", Toast.LENGTH_SHORT).show()
        } else {
            if (language.isNotBlank()) speech.language = Locale.forLanguageTag(language)
            speech.speak(word, TextToSpeech.QUEUE_FLUSH, null, "word")
        }
    }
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

// which card comes first in the popup, moved a step at a time
@Composable
private fun DictionaryOrder(repository: DictionaryRepository) {
    val installed by repository.installed.collectAsStateWithLifecycle()
    val online by repository.online.collectAsStateWithLifecycle()
    val order by repository.order.collectAsStateWithLifecycle()
    val hidden by repository.hidden.collectAsStateWithLifecycle()
    val sources = sourcesInOrder(installed.filter { it.id !in hidden }, online, order)
    if (sources.size < 2) return

    val latestSources by rememberUpdatedState(sources)
    fun move(from: Int, to: Int) {
        val keys = latestSources.map { it.key }.toMutableList()
        keys.add(to, keys.removeAt(from))
        repository.setOrder(keys)
    }

    // the row in hand follows the finger, and the rows it passes step out of its way
    var held by remember { mutableStateOf<String?>(null) }
    var moved by remember { mutableFloatStateOf(0f) } // how far the finger has taken it
    var step by remember { mutableFloatStateOf(0f) } // from one row to the next
    val gap = with(LocalDensity.current) { 8.dp.toPx() } // what SettingsGroup puts between rows
    val from = sources.indexOfFirst { it.key == held }
    val to = if (from < 0 || step == 0f) from
    else (from + (moved / step).roundToInt()).coerceIn(sources.indices)
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(to) {
        if (held != null) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    SettingsGroup("Order in the popup", Icons.Default.SwapVert) {
        sources.forEachIndexed { index, source ->
            key(source.key) {
                val inHand = source.key == held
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
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shadowElevation = lift,
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (inHand) 1f else 0f)
                        .onSizeChanged { step = it.height + gap }
                        .graphicsLayer {
                            translationY = if (inHand) {
                                // no further than the ends of the list
                                moved.coerceIn(-latestIndex * step, (sources.lastIndex - latestIndex) * step)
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
                                }.takeIf { index < sources.lastIndex },
                            )
                        },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 16.dp),
                    ) {
                        Text(
                            text = "${(if (inHand) to else index) + 1}. ${source.name}",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        // dragging starts here only, so the sheet can still be scrolled
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(56.dp)
                                .pointerInput(source.key, sources.size) {
                                    detectDragGestures(
                                        onDragStart = {
                                            moved = 0f
                                            held = source.key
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
                            Icon(Icons.Default.DragHandle, contentDescription = "Drag to reorder")
                        }
                    }
                }
            }
        }
    }
}

/** Adding and removing offline dictionaries, and switching the online ones. */
@Composable
internal fun DictionarySettings() {
    val repository = rememberDictionaries()
    val context = LocalContext.current
    val installed by repository.installed.collectAsStateWithLifecycle()
    val online by repository.online.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var adding by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        if (it.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            adding = true
            val added = repository.import(it)
            adding = false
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
    SwitchRow("Define on long press", onLongPress) { repository.setDefineOnLongPress(it) }

    SettingsGroup("On this phone", Icons.AutoMirrored.Filled.MenuBook) {
        installed.forEach { dictionary ->
            val shown = dictionary.id !in hidden
            BouncyRow(
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                action = {
                    toggleable(shown, it, null, role = Role.Switch) { on ->
                        repository.setShown(dictionary.id, on)
                    }
                },
            ) {
                Column(Modifier.weight(1f)) {
                    Text(dictionary.name, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = if (shown) "Shown" else "Hidden",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = shown, onCheckedChange = null)
                IconButton(onClick = { removing = dictionary }) {
                    Icon(Icons.Default.Delete, contentDescription = "Remove ${dictionary.name}")
                }
            }
        }
        ActionRow(
            title = if (adding) "Adding…" else "Add from a file",
            icon = Icons.Default.Add,
            detail = "A StarDict archive, or its files picked together",
            enabled = !adding,
        ) { picker.launch(arrayOf("*/*")) }
    }

    DictionaryOrder(repository)

    FreeDictionaries(repository)

    SettingsGroup("Online", Icons.Default.Language) {
        OnlineSource.entries.forEach { source ->
            SwitchRow(source.label, source in online) { repository.setOnline(source, it) }
        }
        if (OnlineSource.TRANSLATION in online) {
            var target by remember { mutableStateOf(repository.translateTo) }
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
        if (OnlineSource.MERRIAM_WEBSTER in online) {
            var key by remember { mutableStateOf(repository.merriamKey) }
            OutlinedTextField(
                value = key,
                onValueChange = {
                    key = it
                    repository.merriamKey = it
                },
                label = { Text("Merriam-Webster key") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = "Free for personal use: register at dictionaryapi.com and ask for the " +
                        "Collegiate Dictionary.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = "These receive the word or passage you look up.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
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

    SettingsGroup("Get free dictionaries", Icons.Default.Download) {
        DownloadRow(englishDictionary, download, repository)

        val all = catalogue
        if (all == null) {
            ActionRow(
                title = if (loading) "Getting the list…" else "Other languages",
                icon = Icons.Default.Language,
                detail = if (failed) "Couldn't get the list. Check your connection."
                else "Two-language dictionaries from FreeDict",
                trailing = Icons.AutoMirrored.Filled.KeyboardArrowRight,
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
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Find a language") },
                singleLine = true,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth(),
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
        icon = Icons.Default.Language,
        detail = when {
            here -> "Downloaded · ${dictionary.source}"
            mine == null -> "${size(dictionary.bytes)} · ${dictionary.source}"
            mine.failed -> "Didn't work. Tap to try again."
            mine.done == null -> "Unpacking…"
            else -> "Downloading ${(mine.done * 100).toInt()}% · tap to cancel"
        },
        trailing = when {
            running -> Icons.Default.Close
            here -> Icons.Default.Check
            else -> Icons.Default.Download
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
