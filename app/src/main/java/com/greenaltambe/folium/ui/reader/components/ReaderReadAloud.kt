package com.greenaltambe.folium.ui.reader.components

import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import com.greenaltambe.folium.ui.theme.shrinkVertically
import com.greenaltambe.folium.ui.theme.expandVertically
import com.greenaltambe.folium.ui.icons.Ph
import androidx.compose.material3.TextButton
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import android.provider.Settings
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import com.greenaltambe.folium.ui.theme.fadeIn
import com.greenaltambe.folium.ui.theme.fadeOut
import com.greenaltambe.folium.ui.theme.scaleIn
import com.greenaltambe.folium.ui.theme.scaleOut
import com.greenaltambe.folium.ui.theme.slideInVertically
import com.greenaltambe.folium.ui.theme.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.greenaltambe.folium.ui.reader.buildSentencesScript
import com.greenaltambe.folium.ui.reader.buildSpeakingScript
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONObject

/**
 * Speaks the book's language, but only when the voice chosen in the phone's settings is for
 * another one: setting it regardless would swap that voice for the language's stock one.
 */
internal fun TextToSpeech.useBookLanguage(tag: String) {
    if (tag.isBlank()) return
    val wanted = Locale.forLanguageTag(tag)
    fun code(locale: Locale?) = runCatching { locale?.isO3Language }.getOrNull()
    val chosen = runCatching { defaultVoice?.locale }.getOrNull()
    if (code(chosen) == code(wanted)) {
        runCatching { defaultVoice?.let { voice = it } }
    } else if (isLanguageAvailable(wanted) >= TextToSpeech.LANG_AVAILABLE) {
        language = wanted
    }
}

// the speed or pitch chosen in the phone's own speech settings, 1 being normal
private fun phoneSetting(context: Context, name: String): Float =
    Settings.Secure.getInt(context.contentResolver, name, 100) / 100f

private class Sentence(val start: Int, val end: Int, val text: String)

// the chapter's sentences, and which of them is at the top of the screen
private suspend fun readSentences(view: WebView): Pair<List<Sentence>, Int> {
    val json = suspendCancellableCoroutine { next ->
        view.evaluateJavascript(buildSentencesScript()) { next.resume(it) }
    }
    return runCatching {
        val result = JSONObject(json)
        val all = result.getJSONArray("all")
        List(all.length()) {
            val one = all.getJSONArray(it)
            Sentence(one.getInt(0), one.getInt(1), one.getString(2))
        } to result.getInt("first")
    }.getOrDefault(emptyList<Sentence>() to 0)
}

/**
 * Reads the book aloud a sentence at a time, marking the one being said, from what is on the
 * screen onwards and on into the following chapters. Stops when the reader leaves the app.
 *
 * While it is on, a tap on the page plays or pauses, and dragging a finger up or down moves the
 * mark. The controls show while it is paused, or when asked for with the round button.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReadAloud(
    pageState: WebViewBridgeState,
    chapterIndex: Int,
    language: String,
    rate: Float,
    pitch: Float,
    onVoice: (rate: Float, pitch: Float) -> Unit,
    hasPreviousChapter: Boolean,
    hasNextChapter: Boolean,
    onPreviousChapter: () -> Unit,
    onNextChapter: () -> Unit,
    showControls: Boolean, // nothing is in front of the page
    waiting: Boolean, // a break is on
    footerAtTop: Boolean, // whether the status bar is up there
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var playing by remember { mutableStateOf(true) }
    var open by remember { mutableStateOf(true) } // the controls
    var voice by remember { mutableStateOf(false) } // volume, pitch and speed are showing
    var moving by remember { mutableStateOf(false) } // a finger is moving the mark
    var ready by remember { mutableStateOf(false) }
    var sentences by remember { mutableStateOf<List<Sentence>?>(null) }
    var index by remember { mutableIntStateOf(0) }
    var follow by remember { mutableStateOf(true) } // the next mark is to be brought into view
    var jumps by remember { mutableIntStateOf(0) } // moving starts the speaking again
    var said by remember { mutableStateOf<CompletableDeferred<Unit>?>(null) }
    val latestClose by rememberUpdatedState(onClose)
    val latestNext by rememberUpdatedState(onNextChapter)
    val latestHasNext by rememberUpdatedState(hasNextChapter)
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    fun fail(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        latestClose()
    }

    val speech = remember {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context.applicationContext) { status ->
            if (status != TextToSpeech.SUCCESS) {
                fail("This phone has no voice to read with")
                return@TextToSpeech
            }
            engine?.useBookLanguage(language)
            ready = true
        }
        engine!!
    }

    DisposableEffect(speech) {
        speech.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) {
                said?.takeIf { utteranceId == it.hashCode().toString() }?.complete(Unit)
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = onDone(utteranceId)
        })
        // a call or another player takes over: wait to be resumed
        val focus = AudioManager.OnAudioFocusChangeListener { if (it < 0) playing = false }
        @Suppress("DEPRECATION")
        audio.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
        onDispose {
            @Suppress("DEPRECATION")
            audio.abandonAudioFocus(focus)
            speech.shutdown()
            pageState.webView?.evaluateJavascript(buildSpeakingScript(-1, -1), null)
        }
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) playing = false
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    // the sentences of whichever chapter is showing
    LaunchedEffect(chapterIndex) {
        sentences = null
        index = 0
        while (!pageState.isPageLoaded) delay(100)
        delay(300) // for the page to be scrolled to its place
        val view = pageState.webView ?: return@LaunchedEffect
        val (all, first) = readSentences(view)
        index = first
        follow = true
        sentences = all
    }

    fun jump(to: Int) {
        val count = sentences?.size ?: return
        index = to.coerceIn(0, (count - 1).coerceAtLeast(0))
        follow = true
        jumps++
    }

    // the page hands its taps and up and down drags to us
    DisposableEffect(pageState) {
        pageState.speechTap = {
            // controls opened over a playing voice are only put away
            if (playing && open) open = false
            else {
                playing = !playing
                open = !playing
            }
        }
        pageState.speechDrag = { steps ->
            moving = true
            open = false // out of the way of what is being chosen
            jump(index + steps)
        }
        pageState.speechDragEnd = { moving = false }
        onDispose {
            pageState.speechTap = null
            pageState.speechDrag = null
            pageState.speechDragEnd = null
        }
    }

    // the mark goes with the sentence, whether or not it is being said
    LaunchedEffect(sentences, index, jumps) {
        val sentence = sentences?.getOrNull(index) ?: return@LaunchedEffect
        pageState.webView?.evaluateJavascript(
            buildSpeakingScript(
                sentence.start, sentence.end, follow,
                lowest = if (!open) 0.85f else if (voice) 0.5f else 0.75f, // above the controls
            ),
            null,
        )
        follow = false
    }

    LaunchedEffect(playing, ready, sentences, rate, pitch, jumps, waiting, moving) {
        val list = sentences ?: return@LaunchedEffect
        if (!playing || !ready || waiting || moving) return@LaunchedEffect
        // on top of what the phone is set to, so that 1× sounds as it does elsewhere
        speech.setSpeechRate(rate * phoneSetting(context, Settings.Secure.TTS_DEFAULT_RATE))
        speech.setPitch(pitch * phoneSetting(context, Settings.Secure.TTS_DEFAULT_PITCH))
        try {
            while (index < list.size) {
                val done = CompletableDeferred<Unit>()
                said = done
                val queued = speech.speak(
                    list[index].text, TextToSpeech.QUEUE_FLUSH, Bundle(), done.hashCode().toString()
                )
                if (queued != TextToSpeech.SUCCESS) {
                    fail("Couldn't read this aloud")
                    return@LaunchedEffect
                }
                done.await()
                index++
            }
        } finally {
            speech.stop()
        }
        delay(400)
        if (latestHasNext) latestNext() else latestClose()
    }

    if (!showControls) return
    BackHandler(onBack = onClose)
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = !open,
            enter = scaleIn(initialScale = 0.9f) + fadeIn(),
            exit = scaleOut(targetScale = 0.9f) + fadeOut(),
            modifier = Modifier
                // above the page, where it covers none of the words; at the foot when the status
                // bar has the top. Left of the corner where a bookmark shows
                .align(if (footerAtTop) Alignment.BottomEnd else Alignment.TopEnd)
                .windowInsetsPadding(
                    if (footerAtTop) WindowInsets.navigationBarsIgnoringVisibility
                    else WindowInsets.navigationBarsIgnoringVisibility.only(WindowInsetsSides.Horizontal)
                )
                .padding(
                    end = if (footerAtTop) 16.dp else 48.dp,
                    top = 4.dp,
                    bottom = if (footerAtTop) 16.dp else 0.dp,
                ),
        ) {
            SmallFloatingActionButton(onClick = { open = true }) {
                Icon(
                    if (playing) Ph.SpeakerHigh else Ph.PauseFill,
                    contentDescription = "Read aloud controls",
                )
            }
        }

        AnimatedVisibility(
            visible = open,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    AnimatedVisibility(voice, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            VolumeStepper(audio)
                            VoiceStepper(Ph.Waveform, "Pitch", pitch, 2f) {
                                onVoice(rate, it)
                            }
                            VoiceStepper(Ph.Gauge, "Speed", rate, 3f) {
                                onVoice(it, pitch)
                            }
                            // the phone's own page for voices and languages
                            TextButton(onClick = {
                                playing = false
                                runCatching {
                                    context.startActivity(Intent("com.android.settings.TTS_SETTINGS"))
                                }.onFailure {
                                    Toast.makeText(
                                        context, "Find Text-to-speech in your phone's settings",
                                        Toast.LENGTH_LONG,
                                    ).show()
                                }
                            }) { Text("Choose a voice") }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        PanelButton(Ph.StopFill, "Stop reading aloud", onClick = onClose)
                        PanelButton(
                            Ph.SkipBackFill, "Previous chapter", hasPreviousChapter,
                            onPreviousChapter,
                        )
                        PanelButton(Ph.RewindFill, "Previous sentence") { jump(index - 1) }
                        FilledIconButton(
                            // the controls stay, to try out the settings by ear
                            onClick = { playing = !playing },
                            modifier = Modifier.size(56.dp),
                        ) {
                            Icon(
                                if (playing) Ph.PauseFill else Ph.PlayFill,
                                contentDescription = if (playing) "Pause" else "Play",
                            )
                        }
                        PanelButton(Ph.FastForwardFill, "Next sentence") { jump(index + 1) }
                        PanelButton(
                            Ph.SkipForwardFill, "Next chapter", hasNextChapter, onNextChapter,
                        )
                        PanelButton(
                            Ph.SlidersHorizontal,
                            if (voice) "Hide voice controls" else "Volume, pitch and speed",
                        ) { voice = !voice }
                    }
                }
            }
        }
    }
}

@Composable
private fun PanelButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(icon, contentDescription = description)
    }
}

// 1× is normal; a tap on the number goes back to it
@Composable
private fun VoiceStepper(
    icon: ImageVector,
    label: String,
    value: Float,
    most: Float,
    onPicked: (Float) -> Unit,
) {
    fun pick(wanted: Float) = onPicked(((wanted * 10).roundToInt() / 10f).coerceIn(0.5f, most))
    Stepper(
        icon, label, "${(value * 10).roundToInt() / 10f}×", value.toDouble(),
        onDecrease = { pick(value - 0.1f) },
        onIncrease = { pick(value + 0.1f) },
        onReset = { pick(1f) },
    )
}

// the phone's media volume, in its own steps
@Composable
private fun VolumeStepper(audio: AudioManager) {
    val most = remember { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }
    var volume by remember {
        mutableIntStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC))
    }
    // the volume keys change it too
    LaunchedEffect(Unit) {
        while (true) {
            delay(300)
            volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        }
    }
    fun set(level: Int) {
        volume = level.coerceIn(0, most)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, volume, 0)
    }
    Stepper(
        Ph.SpeakerHigh, "Volume", "${volume * 100 / most}%", volume.toDouble(),
        onDecrease = { set(volume - 1) },
        onIncrease = { set(volume + 1) },
        onReset = {},
    )
}
