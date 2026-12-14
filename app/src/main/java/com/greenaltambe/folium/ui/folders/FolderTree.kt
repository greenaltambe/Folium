package com.greenaltambe.folium.ui.folders

import com.greenaltambe.folium.ui.library.ShelvedBook

/**
 * The folders between a picked folder and a file in it, from the two document ids. Only providers
 * whose ids are paths (the phone's own storage is one) say this; for others the list is empty.
 */
fun subfolders(treeId: String, documentId: String): List<String> =
    if (!documentId.startsWith(treeId)) emptyList()
    else documentId.removePrefix(treeId).trimStart('/').split('/').dropLast(1)

/** A folder inside the one being looked at, and how many books are anywhere within it. */
data class Folder(val name: String, val books: Int)

data class Contents(val folders: List<Folder>, val books: List<ShelvedBook>)

/** What is in the folder at [path], given each book with the folders it lies under. */
fun contentsOf(books: List<Pair<ShelvedBook, List<String>>>, path: List<String>): Contents {
    val within = books.filter { (_, at) -> at.size >= path.size && at.subList(0, path.size) == path }
    val byName = compareBy<String, String>(String.CASE_INSENSITIVE_ORDER) { it }
    return Contents(
        folders = within.filter { (_, at) -> at.size > path.size }
            .groupingBy { (_, at) -> at[path.size] }.eachCount()
            .map { Folder(it.key, it.value) }
            .sortedWith(compareBy(byName) { it.name }),
        books = within.filter { (_, at) -> at.size == path.size }.map { it.first }
            .sortedWith(compareBy(byName) { it.book.title }),
    )
}

/** The order of folders among themselves. */
enum class FolderOrder(val label: String) { NAME("A to Z"), REVERSE("Z to A"), MOST("Most books") }

/** [items] in [order], by the name and number of books each has; folders that tie go by name. */
fun <T> inOrder(items: List<T>, order: FolderOrder, name: (T) -> String, count: (T) -> Int): List<T> {
    val byName = compareBy<T, String>(String.CASE_INSENSITIVE_ORDER, name)
    return items.sortedWith(
        when (order) {
            FolderOrder.NAME -> byName
            FolderOrder.REVERSE -> byName.reversed()
            FolderOrder.MOST -> compareByDescending<T> { count(it) }.then(byName)
        }
    )
}
