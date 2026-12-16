package com.greenaltambe.folium.ui.discover

import androidx.compose.foundation.layout.windowInsetsPadding
import com.greenaltambe.folium.ui.theme.steadyStatusBars
import com.greenaltambe.folium.ui.navigation.LocalShowPage
import com.greenaltambe.folium.ui.navigation.LocalMenuPages
import com.greenaltambe.folium.ui.navigation.Page
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import com.greenaltambe.folium.ui.navigation.PillMenu
import com.greenaltambe.folium.ui.navigation.PillChoice
import androidx.compose.runtime.setValue
import com.greenaltambe.folium.ui.library.components.heldStage
import com.greenaltambe.folium.ui.library.components.LocalHoldMotion
import com.greenaltambe.folium.ui.library.components.HeldFront
import com.greenaltambe.folium.FoliumApplication
import androidx.compose.runtime.collectAsState
import androidx.compose.material3.ripple
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.greenaltambe.folium.data.download.Catalogue
import com.greenaltambe.folium.data.download.Entry
import com.greenaltambe.folium.data.download.coverOf
import com.greenaltambe.folium.data.download.isBook
import com.greenaltambe.folium.ui.icons.Ph
import com.greenaltambe.folium.ui.library.components.Caption
import com.greenaltambe.folium.ui.library.components.Cover
import com.greenaltambe.folium.ui.library.components.FRONT
import com.greenaltambe.folium.ui.library.components.LIFT
import com.greenaltambe.folium.ui.library.components.LocalScrolled
import com.greenaltambe.folium.ui.library.components.ReportScroll
import com.greenaltambe.folium.ui.library.components.SearchIslands
import com.greenaltambe.folium.ui.library.components.TitleIsland
import com.greenaltambe.folium.ui.reader.components.BouncyChip
import com.greenaltambe.folium.ui.reader.components.BouncyToolbarButton
import java.io.File

/** The picture at [url] as a file on the phone, once it is here. */
@Composable
internal fun remoteCover(url: String?): File? {
    val folder = File(LocalContext.current.cacheDir, "catalogue-covers")
    val picture by produceState<File?>(null, url) {
        value = url?.let { Catalogue.picture(it, folder) }
    }
    return picture
}

/** Free books to be had: Project Gutenberg's, to browse by kind or search. */
@Composable
fun DiscoverScreen(
    navigationBar: @Composable () -> Unit,
    onRead: (String) -> Unit, // a book just saved
    discover: DiscoverViewModel = viewModel(factory = DiscoverViewModel.Factory),
) {
    val open = discover.open
    val library = discover.library
    val root = discover.root
    var adding by remember { mutableStateOf(false) }
    var about by remember { mutableStateOf(false) } // asked for again, from the menu
    // each list, and the front page, keeps its own place
    val front = rememberLazyListState()
    val state = open?.scroll ?: root?.scroll ?: front
    val scrolled = remember { mutableStateOf(false) }
    ReportScroll(state, scrolled)
    BackHandler(open != null || discover.query != null) { discover.back() }
    val preferences = (LocalContext.current.applicationContext as FoliumApplication)
        .container.readerPreferencesRepository
    val holdMotion by remember(preferences) { preferences.holdMotionFlow }.collectAsState(false)

    val site = library?.takeIf { it.web }
    val browser = remember(site?.url) { Browser() }

    // reached from the menu, it offers the way on to the other pages as well
    val pages = LocalMenuPages.current
    val show = LocalShowPage.current
    val elsewhere = if (Page.DISCOVER !in pages) emptyList() else
        (pages - Page.DISCOVER).mapIndexed { at, page ->
            PillChoice(page.label, page.icon, divided = at == 0) { show(page) }
        }

    Scaffold(
        bottomBar = navigationBar,
        topBar = {
            Box {
                // keeps the status bar readable over what scrolls beneath it
                Box(
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsTopHeight(WindowInsets.steadyStatusBars)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.75f))
                )
                CompositionLocalProvider(LocalScrolled provides scrolled) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.steadyStatusBars)
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        if (open != null && discover.query == null) {
                            TitleIsland(open.name, library?.name ?: "Project Gutenberg") {
                                BouncyToolbarButton(Ph.ArrowLeft, "Back", discover::back, compact = true)
                            }
                        } else SearchIslands(
                            Ph.Globe, "Discover", library?.name ?: "Gutenberg", "Title or author",
                            query = discover.query,
                            onQueryChange = discover::typed,
                            onSearchFocus = {},
                            onOptions = null,
                            presence = updateTransition(EnterExitState.Visible, "islands"),
                            name = Modifier,
                            actions = Modifier,
                            onSubmit = discover::search,
                            searchable = site == null &&
                                    (library == null || root?.listing?.search != null),
                            links = if (site == null) null else ({
                                BouncyToolbarButton(
                                    Ph.ArrowLeft, "Back a page", browser::back, compact = true,
                                )
                                BouncyToolbarButton(
                                    Ph.ArrowsClockwise, "Load again", browser::reload,
                                    compact = true,
                                )
                            }),
                            menu = { shown, dismiss ->
                                PillMenu(
                                    shown, (-50).dp, dismiss,
                                    choices(discover, onAbout = { about = true }) { adding = true } +
                                            elsewhere,
                                )
                            },
                        )
                    }
                }
            }
        },
    ) { padding ->
        if (site != null) Website(discover, site, browser, padding)
        else CompositionLocalProvider(LocalHoldMotion provides holdMotion) {
            LazyColumn(
                state = state,
                contentPadding = PaddingValues(
                    top = padding.calculateTopPadding() + 4.dp,
                    bottom = padding.calculateBottomPadding() + 16.dp,
                ),
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    open != null -> list(discover, open.listing)
                    root != null -> list(discover, root.listing)
                    else -> front(discover)
                }
            }
        }
    }

    BookSheet(discover, onRead)
    AddLibrarySheet(discover, adding) { adding = false }
    // taken as read until the preference says otherwise, so it does not flash up
    val seen by remember(preferences) { preferences.discoverSeenFlow }.collectAsState(true)
    val scope = rememberCoroutineScope()
    AboutDiscoverSheet(about || !seen) {
        about = false
        if (!seen) scope.launch { preferences.setDiscoverSeen() }
    }
}

private val SIDE = Modifier.padding(horizontal = 16.dp)

// the libraries, a way to add one, and to take away the one in view
private fun choices(
    discover: DiscoverViewModel, onAbout: () -> Unit, onAdd: () -> Unit,
): List<PillChoice> {
    val at = discover.library
    return buildList {
        add(PillChoice("Project Gutenberg", Ph.Globe, at == null) { discover.use(null) })
        discover.libraries.forEach { library ->
            val icon = if (library.web) Ph.ArrowSquareOut else Ph.Books
            add(PillChoice(library.name, icon, library == at) { discover.use(library) })
        }
        add(PillChoice("Add a library", Ph.Plus) { onAdd() })
        add(PillChoice("About Discover", Ph.Info) { onAbout() })
        if (at != null) add(PillChoice("Remove this library", Ph.Trash) { discover.remove(at) })
    }
}

private fun LazyListScope.front(discover: DiscoverViewModel) {
    item { Heading("Popular", "See all") { discover.show("Popular", discover.popular) } }
    item {
        Loading(discover, discover.popular)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
        ) {
            items(discover.popular.entries.filter(::isBook).take(12)) { entry ->
                BigCover(discover, entry)
            }
        }
        Waiting(discover, discover.popular)
    }
    item { Heading("Browse") }
    item {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
        ) {
            items(Topic.entries) { topic -> Tile(topic) { discover.show(topic) } }
        }
    }
    item { Heading("Latest", "See all") { discover.show("Latest", discover.latest) } }
    item {
        Loading(discover, discover.latest)
        Waiting(discover, discover.latest)
    }
    itemsIndexed(discover.latest.entries.filter(::isBook).take(5)) { at, entry ->
        if (at > 0) Line()
        BookRow(discover, entry)
    }
    item {
        BouncyChip(
            onClick = discover::surprise,
            modifier = SIDE.fillMaxWidth().padding(top = 8.dp),
        ) { Text("Surprise me") }
    }
    item {
        Text(
            "Books from Project Gutenberg are public domain in the USA. Check the law where you live.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
    }
}

private fun LazyListScope.list(discover: DiscoverViewModel, listing: Listing) {
    val (books, others) = listing.entries.partition(::isBook)
    item { Loading(discover, listing) }
    // ways on to authors, subjects and the like: chips over the books, or the list itself
    if (books.isNotEmpty() && others.isNotEmpty()) item {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
        ) {
            items(others) { entry ->
                BouncyChip(onClick = { discover.open(entry) }, minHeight = 48.dp) {
                    Text(entry.title)
                }
            }
        }
    }
    val shown = books.ifEmpty { others }
    itemsIndexed(shown) { at, entry ->
        // nearing the end asks for more
        if (at >= shown.lastIndex - 3 && !listing.failed) {
            LaunchedEffect(listing.next) { discover.more(listing) }
        }
        if (at > 0) Line()
        BookRow(discover, entry)
    }
    item { Waiting(discover, listing) }
}

// the first page of a list is fetched when it is first shown
@Composable
private fun Loading(discover: DiscoverViewModel, listing: Listing) {
    LaunchedEffect(listing) {
        if (listing.entries.isEmpty()) discover.more(listing)
    }
}

// what stands under a list: working, failed, or nothing there
@Composable
private fun Waiting(discover: DiscoverViewModel, listing: Listing) {
    val empty = listing.entries.isEmpty()
    if (!listing.loading && !listing.failed && !empty) return
    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().padding(24.dp)) {
        when {
            listing.failed -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Couldn't get the list. Check your connection.")
                BouncyChip(onClick = { discover.more(listing) }) { Text("Try again") }
            }

            listing.loading || listing.next != null -> CircularProgressIndicator()
            else -> Text("Nothing found")
        }
    }
}

@Composable
private fun Heading(title: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(start = 24.dp, end = 16.dp, top = 8.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (action != null) Text(
            action,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .clickable(onClickLabel = "$action of $title", role = Role.Button, onClick = onAction)
                .padding(horizontal = 8.dp, vertical = 14.dp),
        )
    }
}

private fun byline(entry: Entry) = entry.authors.joinToString().ifEmpty { entry.detail }

// a cover as the library's grid stands it, drawing out and opening while its line is held
@Composable
private fun Front(
    entry: Entry, author: String?, width: Dp, press: MutableInteractionSource,
    modifier: Modifier = Modifier,
) {
    val pressed by press.collectIsPressedAsState()
    val (_, out) = heldStage(pressed)
    val picture = remoteCover(coverOf(entry))
    HeldFront(
        press, out,
        // silent: the name and author are said by what stands beside it
        modifier.width(width).aspectRatio(2f / 3f).clearAndSetSemantics {},
    ) { front -> Cover(entry.title, author, picture, front, shape = FRONT) }
}

@Composable
private fun BigCover(discover: DiscoverViewModel, entry: Entry) {
    val press = remember { MutableInteractionSource() }
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .width(140.dp)
            .clickable(
                interactionSource = press,
                indication = null, // the cover answers the finger
                onClickLabel = "About this book",
            ) { discover.open(entry) }
            .semantics(mergeDescendants = true) {},
    ) {
        Box(contentAlignment = Alignment.Center) {
            Front(entry, byline(entry), 140.dp, press)
            if (discover.opening === entry || discover.isFetching(entry)) CircularProgressIndicator()
        }
        Caption(entry.title, byline(entry))
    }
}

// a line of a list, as bookmarks and highlights are: flat, with the cover to the fore
@Composable
private fun BookRow(discover: DiscoverViewModel, entry: Entry) {
    val book = isBook(entry)
    val press = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = press,
                indication = ripple(), // over the whole row; the cover moves besides
                onClickLabel = if (book) "About this book" else "Open",
            ) {
                discover.open(entry)
            }
            .heightIn(min = 64.dp)
            .padding(horizontal = 24.dp, vertical = 14.dp),
    ) {
        if (book) Front(entry, null, 88.dp, press)
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.weight(1f),
        ) {
            Text(
                entry.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            val by = byline(entry)
            if (by.isNotEmpty()) Text(
                by,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        when {
            discover.opening === entry || discover.isFetching(entry) ->
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)

            book && discover.has(entry.title, byline(entry)) -> Icon(
                Ph.Check, contentDescription = "In your library",
                tint = MaterialTheme.colorScheme.primary,
            )

            else -> Icon(Ph.CaretRight, contentDescription = null, Modifier.size(18.dp))
        }
    }
}

@Composable
private fun Line() {
    HorizontalDivider(Modifier.padding(horizontal = 24.dp))
}

// each kind has its own colour: pale with dark lettering by day, deep with pale lettering by night
private fun look(topic: Topic): Pair<ImageVector, Color> = when (topic) {
    Topic.FICTION -> Ph.BookOpen to Color(0xFFFFC49B)
    Topic.ADVENTURE -> Ph.Compass to Color(0xFFFFE57A)
    Topic.DETECTIVE -> Ph.Detective to Color(0xFFA9E5E3)
    Topic.ROMANCE -> Ph.Heart to Color(0xFFFFC7DC)
    Topic.SCIENCE_FICTION -> Ph.Planet to Color(0xFFCFC4FF)
    Topic.POETRY -> Ph.Feather to Color(0xFFC8EBA8)
    Topic.HISTORY -> Ph.Scroll to Color(0xFFE6D3B5)
    Topic.CHILDREN -> Ph.Balloon to Color(0xFFB7DCFF)
}

@Composable
private fun Tile(topic: Topic, onClick: () -> Unit) {
    val (icon, tint) = look(topic)
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val fill = if (dark) Color(tint.red * 0.32f, tint.green * 0.32f, tint.blue * 0.32f) else tint
    val ink = if (dark) Color.White else Color(0xFF1C1B1F)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = fill,
        contentColor = ink,
        modifier = Modifier
            .width(112.dp)
            .heightIn(min = 120.dp),
    ) {
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.heightIn(min = 120.dp).padding(12.dp),
        ) {
            Text(topic.label, style = MaterialTheme.typography.titleSmall, maxLines = 2)
            Icon(icon, contentDescription = null, Modifier.align(Alignment.End).size(36.dp))
        }
    }
}
