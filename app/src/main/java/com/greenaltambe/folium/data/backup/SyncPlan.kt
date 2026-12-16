package com.greenaltambe.folium.data.backup

import com.greenaltambe.folium.data.db.BookState
import com.greenaltambe.folium.data.db.Bookmark
import com.greenaltambe.folium.data.db.Change
import com.greenaltambe.folium.data.db.Highlight
import com.greenaltambe.folium.data.db.SavedWord
import com.greenaltambe.folium.data.db.collectionOf
import com.greenaltambe.folium.data.db.memberOf
import com.greenaltambe.folium.data.db.passageOf
import com.greenaltambe.folium.data.db.placeOf

/** A book's place in a collection, by name; favourites has none. */
data class Member(val collection: String, val bookHash: String)

/**
 * What this device has to do to take in another's library. Highlights and bookmarks to drop or
 * repaint carry this device's own numbers; those to add carry none.
 */
data class SyncPlan(
    val changes: List<Change>, // theirs that are later than anything noted here
    val addHighlights: List<Highlight>,
    val editHighlights: List<Highlight>,
    val dropHighlights: List<Highlight>,
    val addBookmarks: List<Bookmark>,
    val dropBookmarks: List<Bookmark>,
    val words: List<SavedWord>,
    val dropWords: List<String>,
    val addCollections: List<String>,
    val dropCollections: List<String>,
    val addMembers: List<Member>,
    val dropMembers: List<Member>,
    val books: List<BookState>,
)

private fun members(library: Backup) =
    library.favourites.map { Member("", it) } +
            library.collections.flatMap { saved -> saved.books.map { Member(saved.name, it) } }

/** Where two devices disagree, the later action wins. */
fun plan(mine: Backup, theirs: Backup): SyncPlan {
    val noted = mine.changes.associateBy { it.kind to it.item }
    val later = theirs.changes.filter { it.at > (noted[it.kind to it.item]?.at ?: Long.MIN_VALUE) }
    val news = later.associateBy { it.kind to it.item }
    val now = noted + news

    // removed, and not made again since
    fun dead(kind: String, item: String, made: Long = Long.MIN_VALUE): Boolean {
        val change = now[kind to item] ?: return false
        return change.gone && made <= change.at
    }

    fun deadHighlight(it: Highlight) = dead(Change.HIGHLIGHT, passageOf(it), it.createdAt)
    fun deadBookmark(it: Bookmark) = dead(Change.BOOKMARK, placeOf(it), it.createdAt)
    fun deadWord(it: SavedWord) = dead(Change.WORD, it.word, it.lookedAt)
    fun deadCollection(name: String) = dead(Change.COLLECTION, collectionOf(name))
    fun deadMember(it: Member) = dead(Change.MEMBER, memberOf(it.collection, it.bookHash)) ||
            it.collection.isNotEmpty() && deadCollection(it.collection)

    val theirPassages = theirs.highlights.associateBy(::passageOf)
    val edited = mine.highlights.mapNotNull { own ->
        val passage = passageOf(own)
        val change = news[Change.HIGHLIGHT to passage]
        val other = theirPassages[passage]
        if (change == null || change.gone || other == null) null
        else own.copy(note = other.note, color = other.color).takeIf { it != own }
    }

    val ownWords = mine.words.associateBy { it.word }
    val words = theirs.words.filterNot(::deadWord).mapNotNull { other ->
        val own = ownWords[other.word]
        merged(own, other).takeIf { it != own }
    }

    val heldCollections = mine.collections.map { collectionOf(it.name) }.toSet()
    val heldMembers = members(mine).map { memberOf(it.collection, it.bookHash) }.toSet()

    val ownBooks = mine.books.associateBy { it.bookHash }
    val books = theirs.books.mapNotNull { other ->
        val own = ownBooks[other.bookHash]
        var result = merged(own, other)
        // a part that either has noted is taken whole from whichever noted it later, so that
        // setting something back to nothing carries too
        fun from(kind: String): BookState? = when {
            (kind to other.bookHash) in news -> other
            (kind to other.bookHash) in noted -> own
            else -> null
        }
        from(Change.STATUS)?.let { result = result.copy(status = it.status) }
        from(Change.SERIES)?.let {
            result = result.copy(series = it.series, seriesIndex = it.seriesIndex)
        }
        from(Change.NAMES)?.let { result = result.copy(title = it.title, author = it.author) }
        from(Change.HIDDEN)?.let { result = result.copy(hidden = it.hidden) }
        result.takeIf { it != own }
    }

    return SyncPlan(
        changes = later,
        addHighlights = newHighlights(mine.highlights, theirs.highlights).filterNot(::deadHighlight),
        editHighlights = edited,
        dropHighlights = mine.highlights.filter(::deadHighlight),
        addBookmarks = newBookmarks(mine.bookmarks, theirs.bookmarks).filterNot(::deadBookmark),
        dropBookmarks = mine.bookmarks.filter(::deadBookmark),
        words = words,
        dropWords = mine.words.filter(::deadWord).map { it.word },
        addCollections = theirs.collections.map { it.name }
            .filter { collectionOf(it) !in heldCollections && !deadCollection(it) },
        dropCollections = mine.collections.map { it.name }.filter(::deadCollection),
        addMembers = members(theirs).filter {
            memberOf(it.collection, it.bookHash) !in heldMembers && !deadMember(it)
        },
        dropMembers = members(mine).filter(::deadMember),
        books = books,
    )
}
