package com.greenaltambe.folium.ui.navigation

import com.greenaltambe.folium.ui.theme.appDark
import com.greenaltambe.folium.ui.icons.Ph
import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.ripple
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.animation.AnimatedVisibility
import com.greenaltambe.folium.ui.theme.Crossfade
import com.greenaltambe.folium.ui.theme.animateColorAsState
import androidx.compose.animation.core.Spring
import com.greenaltambe.folium.ui.theme.animateDpAsState
import com.greenaltambe.folium.ui.theme.animateFloatAsState
import androidx.compose.animation.core.spring
import com.greenaltambe.folium.ui.theme.expandHorizontally
import com.greenaltambe.folium.ui.theme.fadeIn
import com.greenaltambe.folium.ui.theme.fadeOut
import com.greenaltambe.folium.ui.theme.scaleIn
import com.greenaltambe.folium.ui.theme.scaleOut
import com.greenaltambe.folium.ui.theme.shrinkHorizontally
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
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
    // the Library tab's other view, so it shares its page
    FOLDERS(FoliumAppScreen.Library, "Folders", Ph.Folder, Ph.FolderFill),
    DISCOVER(FoliumAppScreen.Discover, "Discover", Ph.Globe, Ph.Globe),
    JOURNAL(FoliumAppScreen.Journal, "Journal", Ph.BookmarksSimple, Ph.BookmarksSimpleFill),
    STATISTICS(FoliumAppScreen.Statistics, "Statistics", Ph.ChartBar, Ph.ChartBarFill),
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
    pages: List<Page>, // those with a button here
    current: Page,
    onSelect: (Page) -> Unit,
    reading: String?,
    onContinue: () -> Unit,
    onDetails: () -> Unit, // of the book to go on with, asked for by holding
) {
    // on pale pages a dark shade reads as a grey smudge, so there it is only a hint
    val shade = if (appDark()) 0.32f else 0.1f
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            // a soft shade under the buttons, so they stand off whatever is passing beneath
            .background(
                Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = shade)))
            )
            .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
            .padding(start = 8.dp, top = 24.dp, end = 8.dp, bottom = 12.dp),
    ) {
        HorizontalFloatingToolbar(
            expanded = true,
            contentPadding = PaddingValues(6.dp),
            modifier = Modifier.floating(),
            content = {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    pages.forEach { page ->
                        val chosen = page == current
                        NavButton(
                            icon = if (chosen) page.chosenIcon else page.icon,
                            label = page.label,
                            chosen = chosen,
                            onClick = { onSelect(page) }, // again, on the one chosen, too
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
private fun NavButton(icon: ImageVector, label: String, chosen: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed = pressedBy(source)
    val width by animateDpAsState(
        if (chosen) 84.dp else 76.dp,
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
            // no narrower than this; a large text size widens it rather than cutting the name
            .widthIn(min = width)
            .heightIn(min = 52.dp)
            .scale(scale)
            .semantics { role = Role.Tab },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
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
