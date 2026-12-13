package com.greenaltambe.folium.data.parser

/**
 * A picture in the book. [ordinal] counts the pictures before it in its chapter, which is how the
 * page finds it again. [path] is its entry in the book.
 */
data class BookImage(val chapterIndex: Int, val ordinal: Int, val path: String)

private val comments = Regex("(?s)<!--.*?-->")
// the same elements, in the same order, as the page's 'img, image'
private val pictureTags = Regex("(?i)<(img|image)\\b[^>]*>")
private val source = Regex("(?i)\\ssrc\\s*=\\s*([\"'])(.*?)\\1")
private val link = Regex("(?i)\\s(?:xlink:)?href\\s*=\\s*([\"'])(.*?)\\1")

/**
 * The pictures of one chapter. Ones kept elsewhere (web or inline data) are left out.
 *
 * @param decode turns %20 and the like back into the characters of the file's name
 */
fun chapterImages(
    html: String,
    chapterHref: String,
    chapterIndex: Int,
    decode: (String) -> String,
): List<BookImage> = pictureTags.findAll(html.replace(comments, ""))
    .mapIndexedNotNull { ordinal, tag ->
        val attribute = if (tag.groupValues[1].equals("img", true)) source else link
        val address = attribute.find(tag.value)?.groupValues?.get(2)
            ?.substringBefore('#')?.substringBefore('?')
            ?: return@mapIndexedNotNull null
        if (address.isEmpty() || ':' in address) return@mapIndexedNotNull null
        val folder = chapterHref.substringBeforeLast('/', "")
        val path = if (address.startsWith("/")) decode(address) else "$folder/${decode(address)}"
        BookImage(chapterIndex, ordinal, tidyPath(path))
    }
    .toList()

// without "." and "..", so that one file has one name
private fun tidyPath(path: String): String {
    val parts = ArrayDeque<String>()
    path.split('/').forEach {
        when (it) {
            "", "." -> Unit
            ".." -> parts.removeLastOrNull()
            else -> parts.addLast(it)
        }
    }
    return parts.joinToString("/")
}
