package com.greenaltambe.folium.ui.navigation

import com.greenaltambe.folium.ui.icons.Ph
import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.ripple
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.scale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.coerceAtLeast
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalConfiguration

/** The app's pages. */
enum class Page(
    val route: FoliumAppScreen,
    val label: String,
    val icon: ImageVector,
    val chosenIcon: ImageVector,
) {
    LIBRARY(
        FoliumAppScreen.Library, "Library",
        Ph.Books, Ph.BooksFill,
    ),
    FOLDERS(FoliumAppScreen.Folders, "Folders", Ph.Folder, Ph.FolderFill),
    DISCOVER(FoliumAppScreen.Discover, "Discover", Ph.Globe, Ph.Globe),
    JOURNAL(FoliumAppScreen.Journal, "Journal", Ph.BookmarksSimple, Ph.BookmarksSimpleFill),
    SETTINGS(
        FoliumAppScreen.Settings, "Settings", Ph.Gear, Ph.GearFill,
    ),
}

/**
 * The reader's floating pill, holding the pages, with the way back into the book being read
 * beside it. [reading] is that book's title, null when there is none.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun FoliumNavigationBar(
    current: Page,
    onSelect: (Page) -> Unit,
    reading: String?,
    onContinue: () -> Unit,
    onDetails: () -> Unit, // of the book to go on with, asked for by holding
) {
    // five pages and the book to go on with: on a narrow screen the buttons close up
    val tight = LocalConfiguration.current.screenWidthDp < 400
    Row(
        horizontalArrangement = Arrangement.spacedBy(
            if (tight) 4.dp else 8.dp, Alignment.CenterHorizontally,
        ),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            // a soft shade under the buttons, so they stand off whatever is passing beneath
            .background(
                Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.32f)))
            )
            .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
            .padding(start = 8.dp, top = 24.dp, end = 8.dp, bottom = 12.dp),
    ) {
        HorizontalFloatingToolbar(
            expanded = true,
            contentPadding = PaddingValues(if (tight) 4.dp else 6.dp),
            modifier = Modifier.floating(),
            content = {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Page.entries.forEach { page ->
                        val chosen = page == current
                        NavButton(
                            icon = if (chosen) page.chosenIcon else page.icon,
                            label = page.label,
                            chosen = chosen,
                            tight = tight,
                            onClick = { if (!chosen) onSelect(page) },
                        )
                    }
                }
            },
        )
        // comes in beside the pill, which makes room for it
        AnimatedVisibility(
            visible = reading != null,
            enter = expandHorizontally(SETTLE_SIZE) + fadeIn() + scaleIn(SETTLE, 0.6f),
            exit = shrinkHorizontally(SETTLE_SIZE) + fadeOut() + scaleOut(SETTLE, 0.6f),
        ) {
            ContinueButton(reading.orEmpty(), onContinue, onDetails)
        }
    }
}

private val SETTLE = spring<Float>(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)
private val SETTLE_SIZE = spring<IntSize>(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)

private fun Modifier.floating() = shadow(elevation = 14.dp, shape = CircleShape, clip = false)

// whether a finger is on it, kept a moment so that a quick tap is seen
@Composable
private fun pressedBy(source: MutableInteractionSource): Boolean {
    var pressed by remember { mutableStateOf(false) }
    LaunchedEffect(source) {
        source.interactions.collectLatest {
            when (it) {
                is PressInteraction.Press -> pressed = true
                is PressInteraction.Release, is PressInteraction.Cancel -> {
                    delay(120)
                    pressed = false
                }
            }
        }
    }
    return pressed
}

// the toolbar button with its name under it: chosen, it fills and widens; held, it squares off
@Composable
private fun NavButton(
    icon: ImageVector, label: String, chosen: Boolean, tight: Boolean, onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed = pressedBy(source)
    val width by animateDpAsState(
        if (chosen) { if (tight) 62.dp else 72.dp } else { if (tight) 48.dp else 56.dp },
        spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow), label = "width",
    )
    val corner by animateDpAsState(
        when {
            pressed -> 12.dp
            chosen -> 20.dp
            else -> 28.dp
        },
        spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow), label = "corner",
    )
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, SETTLE, label = "scale")
    val container by animateColorAsState(
        if (chosen) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceContainerHighest,
        label = "container",
    )
    val content by animateColorAsState(
        if (chosen) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "content",
    )

    Surface(
        selected = chosen,
        onClick = onClick,
        interactionSource = source,
        shape = RoundedCornerShape(corner.coerceAtLeast(0.dp)),
        color = container,
        contentColor = content,
        modifier = Modifier
            .width(width)
            .heightIn(min = 52.dp)
            .scale(scale)
            .semantics { role = Role.Tab },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(vertical = 6.dp),
        ) {
            Crossfade(icon, label = "icon") { Icon(it, contentDescription = null) }
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

@Composable
private fun ContinueButton(title: String, onClick: () -> Unit, onHold: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed = pressedBy(source)
    val corner by animateDpAsState(
        if (pressed) 14.dp else 32.dp,
        spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow), label = "corner",
    )
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, SETTLE, label = "scale")

    Surface(
        shape = RoundedCornerShape(corner.coerceAtLeast(0.dp)),
        color = MaterialTheme.colorScheme.primaryContainer,
        shadowElevation = 14.dp,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier
            .padding(end = 2.dp)
            .size(64.dp)
            .scale(scale),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.combinedClickable(
                interactionSource = source,
                indication = ripple(),
                role = Role.Button,
                onLongClickLabel = "Which book this is",
                onLongClick = onHold,
                onClick = onClick,
            ),
        ) {
            Icon(
                Ph.BookOpen,
                contentDescription = "Continue reading $title",
            )
        }
    }
}
