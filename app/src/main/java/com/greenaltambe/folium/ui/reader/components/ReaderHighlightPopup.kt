package com.greenaltambe.folium.ui.reader.components

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Share
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.AnimatedContent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.material3.Surface
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.data.db.Highlight

/**
 * A small card for a highlight that was tapped or just made: colour, note, copy and remove.
 * It sits at the end of the screen away from the highlight, so the text stays visible.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReaderHighlightPopup(
    visible: Boolean,
    highlight: Highlight?,
    atTop: Boolean, // true when the highlight is in the lower half of the screen
    barsShown: Boolean,
    colors: List<Int>,
    pageColor: Int?, // the reading theme's colours, for the colour preview
    textColor: Int?,
    onColorSelected: (Highlight, slot: Int) -> Unit,
    onSlotColorChanged: (slot: Int, color: Int) -> Unit,
    onNoteChanged: (Highlight, String?) -> Unit,
    onRemove: (Highlight) -> Unit,
    onCopy: (Highlight) -> Unit,
    onSend: (Highlight) -> Unit,
    onDefine: (Highlight) -> Unit,
    onDismiss: () -> Unit,
) {
    // only composed while open, so it gets Back before the reader does
    if (visible) {
        BackHandler(onBack = onDismiss)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // an invisible layer: tapping outside closes the card, nothing is dimmed
        if (visible) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) { detectTapGestures { onDismiss() } }
            )
        }

        val origin = TransformOrigin(0.5f, if (atTop) 0f else 1f)
        AnimatedVisibility(
            visible = visible && highlight != null,
            enter = scaleIn(initialScale = 0.92f, transformOrigin = origin) + fadeIn(),
            exit = scaleOut(targetScale = 0.92f, transformOrigin = origin) + fadeOut(),
            modifier = Modifier
                .align(if (atTop) Alignment.TopCenter else Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.ime))
                // clear of the top bar and the toolbar when they are showing
                .padding(
                    top = if (barsShown) 68.dp else 8.dp,
                    bottom = if (barsShown) 84.dp else 8.dp,
                ),
        ) {
            if (highlight != null) {
                HighlightCard(
                    highlight, colors, pageColor, textColor,
                    onColorSelected, onSlotColorChanged, onNoteChanged, onRemove, onCopy,
                    onSend, onDefine,
                )
            }
        }
    }
}

// the pages of the card; a submenu replaces the main one and slides back out
private enum class CardPage { MAIN, NOTE, COLORS }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HighlightCard(
    highlight: Highlight,
    colors: List<Int>,
    pageColor: Int?,
    textColor: Int?,
    onColorSelected: (Highlight, slot: Int) -> Unit,
    onSlotColorChanged: (slot: Int, color: Int) -> Unit,
    onNoteChanged: (Highlight, String?) -> Unit,
    onRemove: (Highlight) -> Unit,
    onCopy: (Highlight) -> Unit,
    onSend: (Highlight) -> Unit,
    onDefine: (Highlight) -> Unit,
) {
    key(highlight.id) {
        var page by remember { mutableStateOf(CardPage.MAIN) }
        var note by remember { mutableStateOf(highlight.note.orEmpty()) }
        val slot = highlight.color.coerceIn(colors.indices)

        // the note is saved however the card is closed
        val latestHighlight by rememberUpdatedState(highlight)
        val latestOnNoteChanged by rememberUpdatedState(onNoteChanged)
        DisposableEffect(Unit) {
            onDispose {
                val typed = note.trim().ifEmpty { null }
                if (typed != latestHighlight.note) latestOnNoteChanged(latestHighlight, typed)
            }
        }

        val slots: @Composable () -> Unit = {
            // tapping a slot gives it to this highlight
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                colors.forEachIndexed { index, color ->
                    ColorSlot(
                        color = color,
                        selected = index == slot,
                        description = "Colour ${index + 1}",
                        onClick = { onColorSelected(highlight, index) },
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            shadowElevation = 8.dp,
            modifier = Modifier.padding(8.dp), // room for the shadow
        ) {
            AnimatedContent(
                targetState = page,
                transitionSpec = {
                    // into a submenu from the right, back out to the right
                    val direction = if (targetState == CardPage.MAIN) -1 else 1
                    (slideInHorizontally { direction * it / 3 } + fadeIn(tween(220, delayMillis = 60)))
                        .togetherWith(slideOutHorizontally { -direction * it / 3 } + fadeOut(tween(90)))
                        // the card itself eases to the new page's size
                        .using(SizeTransform { _, _ ->
                            spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)
                        })
                },
                label = "highlightPage",
            ) { shown ->
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .width(320.dp) // room for four tiles
                        .heightIn(max = 440.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                ) {
                    when (shown) {
                        CardPage.MAIN -> {
                            CardBlock {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(Modifier.weight(1f)) { slots() }
                                    FilledTonalIconButton(
                                        onClick = { page = CardPage.COLORS },
                                        shapes = IconButtonDefaults.shapes(),
                                    ) {
                                        Icon(Icons.Default.Palette, contentDescription = "Edit colours")
                                    }
                                }
                            }
                            // the note, or the way to start one
                            Surface(
                                onClick = { page = CardPage.NOTE },
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(16.dp),
                                ) {
                                    Icon(Icons.Default.EditNote, contentDescription = null)
                                    Text(
                                        text = note.ifBlank { "Add a note" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Icon(
                                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CardAction("Copy", Icons.Default.ContentCopy) { onCopy(highlight) }
                                CardAction("Define", Icons.AutoMirrored.Filled.MenuBook) {
                                    onDefine(highlight)
                                }
                                CardAction("Send to", Icons.Default.Share) { onSend(highlight) }
                                CardAction("Remove", Icons.Default.Delete) { onRemove(highlight) }
                            }
                        }

                        CardPage.NOTE -> {
                            PageHeader("Note", onBack = { page = CardPage.MAIN })
                            // ready to type as soon as the page is in
                            val focus = remember { FocusRequester() }
                            LaunchedEffect(Unit) { focus.requestFocus() }
                            TextField(
                                value = note,
                                onValueChange = { note = it },
                                placeholder = { Text("Write something about this passage") },
                                shape = RoundedCornerShape(20.dp),
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                ),
                                minLines = 3,
                                maxLines = 5,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(focus),
                            )
                        }

                        CardPage.COLORS -> {
                            PageHeader("Edit colour ${slot + 1}", onBack = { page = CardPage.MAIN })
                            slots()
                            key(slot) {
                                HighlightColorEditor(
                                    color = colors[slot],
                                    sample = highlight.text.take(60),
                                    pageColor = pageColor,
                                    textColor = textColor,
                                    onColorChanged = { onSlotColorChanged(slot, it) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// a card holding what belongs together, as in the settings
@Composable
private fun CardBlock(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(Modifier.padding(12.dp)) { content() }
    }
}

// a labelled tile, like the text styles in Appearance
@Composable
private fun RowScope.CardAction(label: String, icon: ImageVector, onClick: () -> Unit) {
    BouncyChip(
        onClick = onClick,
        horizontalPadding = 4.dp,
        minHeight = 64.dp,
        modifier = Modifier.weight(1f),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null)
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

// the top of a submenu: a way back, and its name
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PageHeader(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        FilledTonalIconButton(onClick = onBack, shapes = IconButtonDefaults.shapes()) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 12.dp),
        )
    }
}

// a round sample of one slot, ticked when it is the highlight's colour
@Composable
private fun ColorSlot(color: Int, selected: Boolean, description: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            // shown solid here, so faint colours can still be told apart
            .background(Color(color).copy(alpha = 1f))
            .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant,
                shape = CircleShape,
            )
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
    ) {
        if (selected) Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black)
    }
}
