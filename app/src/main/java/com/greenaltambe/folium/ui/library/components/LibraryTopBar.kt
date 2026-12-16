package com.greenaltambe.folium.ui.library.components

import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import com.greenaltambe.folium.ui.theme.steadyStatusBars
import com.greenaltambe.folium.ui.navigation.LocalMenuPages
import com.greenaltambe.folium.ui.navigation.Page
import com.greenaltambe.folium.ui.navigation.PagesMenu
import androidx.compose.foundation.background
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import com.greenaltambe.folium.ui.navigation.SettingsButton
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.animation.core.Transition
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.EnterExitState
import com.greenaltambe.folium.ui.theme.togetherWith
import com.greenaltambe.folium.ui.theme.scaleOut
import com.greenaltambe.folium.ui.theme.scaleIn
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.AnimatedContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.wrapContentWidth
import com.greenaltambe.folium.ui.icons.Ph
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import com.greenaltambe.folium.ui.reader.components.BouncyToolbarButton
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import com.greenaltambe.folium.ui.theme.animateFloatAsState
import com.greenaltambe.folium.ui.theme.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import com.greenaltambe.folium.ui.theme.expandHorizontally
import com.greenaltambe.folium.ui.theme.fadeIn
import com.greenaltambe.folium.ui.theme.fadeOut
import com.greenaltambe.folium.ui.theme.shrinkHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.IconButton
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction

/**
 * Top bar for the library screen: islands floating over the books, which scroll beneath them.
 */
@Composable
fun LibraryTopBar(
    count: Int, // how many books are showing
    query: String?,
    onQueryChange: (String?) -> Unit,
    onSearchFocus: (Boolean) -> Unit, // whether the field is being typed in
    onOptions: () -> Unit, // which books show, and how
    series: String?, // whose shelf is open
    onCloseSeries: () -> Unit,
    picked: Int?, // how many books, while picking several
    onStopPicking: () -> Unit,
    onSetSeries: () -> Unit,
    onSelectAll: () -> Unit,
    onPickedOptions: () -> Unit, // what else can be done with them
    onSearch: () -> Unit, // within the series or group that is open
    onSeriesOptions: (() -> Unit)?, // the open series' menu; null when it is not a series
    modifier: Modifier = Modifier,
) {
    // the islands change hands one by one: the old fold away, then the new come up
    AnimatedContent(
        targetState = Triple(picked, series.takeIf { query == null }, onSeriesOptions != null),
        contentKey = { (picking, shelf, _) -> if (picking != null) 1 else if (shelf != null) 2 else 0 },
        transitionSpec = {
            EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished using
                    SizeTransform(clip = false) // the islands' shadows stay whole
        },
        label = "bar",
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.steadyStatusBars),
    ) { (picking, shelf, configurable) ->
        val left = islandComes(0f)
        val right = islandComes(1f)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
        ) {
            when {
                picking != null -> {
                    TitleIsland("$picking selected", modifier = left) {
                        BouncyToolbarButton(Ph.X, "Stop selecting", onStopPicking, compact = true)
                    }
                    Island(right) {
                        BouncyToolbarButton(Ph.ListChecks, "Select all", onSelectAll, compact = true)
                        if (picking > 0) {
                            BouncyToolbarButton(Ph.Bookmarks, "Set series", onSetSeries, compact = true)
                            BouncyToolbarButton(
                                Ph.DotsThreeVerticalBold, "More actions", onPickedOptions,
                                compact = true,
                            )
                        }
                    }
                }
                shelf != null -> {
                    TitleIsland(shelf, modifier = left) {
                        BouncyToolbarButton(Ph.ArrowLeft, "Back", onCloseSeries, compact = true)
                    }
                    Island(right) {
                        BouncyToolbarButton(Ph.MagnifyingGlass, "Search", onSearch, compact = true)
                        // a series is always in its volumes' order: it has nothing to sort
                        if (configurable) BouncyToolbarButton(
                            Ph.SlidersHorizontal, "Series options",
                            { onSeriesOptions?.invoke() }, compact = true,
                        ) else BouncyToolbarButton(
                            Ph.SlidersHorizontal, "View options", onOptions, compact = true,
                        )
                    }
                }
                else -> {
                    val pages = LocalMenuPages.current
                    SearchIslands(
                    Ph.Books, "Library", if (count == 1) "1 book" else "$count books",
                    "Title, author or series", query, onQueryChange, onSearchFocus, onOptions,
                    presence = transition,
                    // comes up as the others do, and is folded to its icon before it goes
                    name = Modifier.animateEnterExit(
                        enter = islandIn(0f),
                        // waits for the name to fold down to its icon
                        exit = islandOut(0f, after = 80),
                    ),
                    actions = right,
                    menu = if (pages.isEmpty()) null else ({ open, dismiss ->
                        PagesMenu(open, Page.LIBRARY, offset = (-50).dp, dismiss)
                    }),
                    links = { SettingsButton() },
                )
                }
            }
        }
    }
}

// each island comes from its own end of the bar, growing without a bounce
internal fun AnimatedVisibilityScope.islandComes(end: Float) = Modifier.animateEnterExit(
    enter = islandIn(end),
    exit = islandOut(end),
)

// short and slight: these are seen many times over, so they only need to say what changed.
// Coming is a little slower than going, and settles; going gets quickly out of the way
private fun islandIn(end: Float) =
    scaleIn(tween(180, ARRIVES, LinearOutSlowInEasing), 0.85f, TransformOrigin(end, 0.5f)) +
            fadeIn(tween(140, ARRIVES))

private fun islandOut(end: Float, after: Int = 0) =
    scaleOut(tween(90, after, FastOutLinearInEasing), 0.85f, TransformOrigin(end, 0.5f)) +
            fadeOut(tween(90, after))

// when the new islands start up, the old being all but gone
private const val ARRIVES = 60

// how long the search takes to open and to close
private const val SEARCH_OPENS_IN = 240

/**
 * The library's name and buttons. Searching draws the name in to its icon, and stretches the
 * search button's island into the field, at the same height.
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
internal fun RowScope.SearchIslands(
    icon: ImageVector,
    title: String,
    detail: String,
    hint: String,
    query: String?,
    onQueryChange: (String?) -> Unit,
    onSearchFocus: (Boolean) -> Unit,
    onOptions: (() -> Unit)?, // null where there is nothing to arrange
    presence: Transition<EnterExitState>, // whether this set of islands is coming or going
    name: Modifier,
    actions: Modifier,
    onSubmit: () -> Unit = {}, // the keyboard's search key, where typing alone does not search
    // the menu the whole pill opens, where it has one; drawn [open] or not
    menu: (@Composable (open: Boolean, onDismiss: () -> Unit) -> Unit)? = null,
    searchable: Boolean = true,
    links: (@Composable () -> Unit)? = null, // further buttons, at the far end
) {
    val searching = query != null
    // one curve for everything, so the widths always add up to what there is room for
    val open by animateFloatAsState(if (searching) 1f else 0f, tween(SEARCH_OPENS_IN), label = "search")
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    // not again on coming back to a search already typed
    LaunchedEffect(searching) {
        if (query == null) focusManager.clearFocus()
        else if (query.isEmpty()) {
            withFrameNanos { } // the field may only just have been made
            focus.requestFocus()
        }
    }

    var choosing by remember { mutableStateOf(false) }
    val switches = menu != null
    Island(
        name,
        onClick = if (switches && !searching) ({ choosing = true }) else null,
        clickLabel = "Choose",
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(width = 48.dp, height = 48.dp)
                .clip(CircleShape)
                .then(
                    if (searching) Modifier.clickable(
                        onClickLabel = "Close search", role = Role.Button,
                    ) { onQueryChange(null) } else Modifier
                ),
        ) {
            Icon(icon, contentDescription = if (searching) "Close search" else null)
        }
        presence.AnimatedVisibility(
            visible = { it == EnterExitState.Visible },
            // opens once its island is up
            enter = expandHorizontally(tween(180, ARRIVES + 60)),
            exit = shrinkHorizontally(tween(120)) + fadeOut(tween(90)),
        ) {
            AnimatedVisibility(
                visible = !searching,
                enter = expandHorizontally(tween(SEARCH_OPENS_IN)) + fadeIn(tween(SEARCH_OPENS_IN)),
                exit = shrinkHorizontally(tween(SEARCH_OPENS_IN)) + fadeOut(tween(SEARCH_OPENS_IN / 2)),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(
                            start = if (switches) 6.dp else 0.dp, top = 2.dp, bottom = 2.dp,
                            end = if (switches) 8.dp else 16.dp,
                        )
                        .semantics(mergeDescendants = true) { heading() },
                ) {
                    // large text must leave the buttons their room
                    Column(Modifier.widthIn(max = 128.dp)) { Title(title, detail) }
                    if (switches) Caret(choosing)
                    menu?.invoke(choosing) { choosing = false }
                }
            }
        }
    }
    BoxWithConstraints(
        contentAlignment = Alignment.CenterEnd,
        modifier = Modifier
            .weight(1f)
            .padding(start = 8.dp),
    ) {
        val widest = (maxWidth - 52.dp).coerceAtLeast(0.dp) // less the button and the rim
        if (searchable || onOptions != null || links != null) Island(actions) {
            // the same button throughout: it rides the island's edge as that stretches out
            if (searchable) BouncyToolbarButton(
                Ph.MagnifyingGlass, "Search",
                { if (searching) focus.requestFocus() else onQueryChange("") },
                compact = true,
            )
            if (searching || open > 0f) {
                SearchInput(
                    query = query.orEmpty(),
                    onQueryChange = onQueryChange,
                    closing = !searching,
                    hint = hint,
                    onSubmit = onSubmit,
                    modifier = Modifier
                        // laid out at its full width and cut off, so nothing in it is squeezed
                        .width(widest * open)
                        .clipToBounds()
                        .wrapContentWidth(Alignment.Start, unbounded = true)
                        .width(widest)
                        .focusRequester(focus)
                        .onFocusChanged { onSearchFocus(it.isFocused) },
                )
            }
            AnimatedVisibility(
                visible = !searching,
                enter = expandHorizontally(tween(SEARCH_OPENS_IN)) + fadeIn(tween(SEARCH_OPENS_IN)),
                exit = shrinkHorizontally(tween(SEARCH_OPENS_IN)) + fadeOut(tween(SEARCH_OPENS_IN / 2)),
            ) {
                // the reader's buttons, so every bar in the app responds alike
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onOptions != null) BouncyToolbarButton(
                        Ph.SlidersHorizontal, "View options", onOptions, compact = true,
                    )
                    links?.invoke()
                }
            }
        }
    }
}

// what is typed, bare: the island is its box. The cross empties it, then closes the search
@Composable
private fun SearchInput(
    query: String,
    onQueryChange: (String?) -> Unit,
    closing: Boolean,
    modifier: Modifier = Modifier,
    hint: String,
    onSubmit: () -> Unit = {},
) {
    // the hint and the cross are gone before the field has moved far enough to cut them
    val shown by animateFloatAsState(if (closing) 0f else 1f, tween(90), label = "shown")
    val focusManager = LocalFocusManager.current
    val style = MaterialTheme.typography.bodyLarge
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        textStyle = style.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = {
            focusManager.clearFocus()
            onSubmit()
        }),
        modifier = modifier.height(48.dp),
        decorationBox = { field ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.graphicsLayer { alpha = shown },
            ) {
                Box(Modifier.weight(1f).padding(start = 4.dp)) {
                    if (query.isEmpty()) Text(
                        text = hint,
                        style = style,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false, // cut off, never shortened, while the field moves
                    )
                    field()
                }
                IconButton(onClick = { onQueryChange(if (query.isEmpty()) null else "") }) {
                    Icon(Ph.X, if (query.isEmpty()) "Close search" else "Clear search")
                }
            }
        },
    )
}

// a pill raised off whatever is under it
@Composable
internal fun Island(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null, // where the whole pill is one button
    clickLabel: String? = null,
    content: @Composable RowScope.() -> Unit,
) {
    // flat at the top of the page; the shadow comes once there is something beneath
    val shadow by animateDpAsState(
        if (LocalScrolled.current.value) 6.dp else 0.dp, tween(220), label = "shadow",
    )
    Surface(
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = shadow,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                // before the padding, so the press fills the pill to its edge
                .then(
                    if (onClick != null) Modifier.clickable(
                        onClickLabel = clickLabel, role = Role.Button, onClick = onClick,
                    ) else Modifier
                )
                .padding(2.dp),
            content = content,
        )
    }
}

// where we are: what stands [before] the name, the name, and a line under it
@Composable
internal fun RowScope.TitleIsland(
    title: String,
    detail: String? = null,
    modifier: Modifier = Modifier,
    words: Modifier = Modifier, // on the name itself, which is what a screen reader lands on
    caret: Boolean = false, // the name opens a choice
    open: Boolean = false, // that choice is showing
    onClick: (() -> Unit)? = null, // of the whole pill
    before: @Composable () -> Unit,
) {
    // gives way to the buttons beside it when the name or the text is large
    Island(
        modifier.weight(1f, fill = false).padding(end = 8.dp), onClick, "Books or folders",
    ) {
        before()
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = words
                .padding(
                    start = if (caret) 6.dp else 0.dp, top = 2.dp, bottom = 2.dp,
                    end = if (caret) 8.dp else 16.dp,
                )
                .semantics(mergeDescendants = true) { heading() },
        ) {
            Column(Modifier.weight(1f, fill = false)) { Title(title, detail) }
            if (caret) Caret(open)
        }
    }
}

@Composable
private fun Title(title: String, detail: String?) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    if (detail != null) Text(
        text = detail,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

// in a disc of its own, so it reads as something to press; turns over while the choice shows
@Composable
private fun Caret(open: Boolean) {
    val turn by animateFloatAsState(if (open) 180f else 0f, tween(200), label = "caret")
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .padding(start = 8.dp)
            .size(24.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
    ) {
        Icon(
            Ph.CaretDown, contentDescription = null,
            modifier = Modifier.size(12.dp).graphicsLayer { rotationZ = turn },
        )
    }
}
