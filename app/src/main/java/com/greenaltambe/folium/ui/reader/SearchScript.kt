package com.greenaltambe.folium.ui.reader

import org.json.JSONObject

/**
 * A passage to scroll to once its chapter is on screen: either the [ordinal]th match of [query]
 * (the exact text that matched), the highlight with [highlightId], or the [image]th picture.
 */
data class SearchTarget(
    val query: String = "",
    val ordinal: Int = 0,
    val highlightId: Long? = null,
    val image: Int? = null,
)

/**
 * Removes any earlier highlight, then (if there is a [target]) highlights that match and scrolls
 * to it. Returns true if it was found.
 */
fun buildShowMatchScript(target: SearchTarget?): String {
    val query = JSONObject.quote(target?.query.orEmpty())
    val ordinal = target?.ordinal ?: 0

    return """
        (function() {
            $PAGE_TEXT_JS
            removeMarks('data-folium-match');
            const query = $query;
            if (!query) return false;

            const page = pageText();
            const text = page.text;
            let at = -1;
            for (let n = 0; n <= $ordinal; n++) {
                const next = text.indexOf(query, at < 0 ? 0 : at + query.length);
                if (next < 0) break;
                at = next;
            }
            if (at < 0) return false;

            const first = wrapRange(page.from, at, at + query.length, mark => {
                mark.setAttribute('data-folium-match', '');
                // inline and important, so no theme rule can hide it
                mark.style.setProperty('background-color', '#FFD54F', 'important');
                mark.style.setProperty('color', '#000000', 'important');
            });
            if (!first) return false;

            $PAGING_JS
            reveal(first, 1 / 3);
            return true;
        })();
    """.trimIndent()
}

/** Scrolls to a highlight, which must already be drawn. Returns true if it was found. */
fun buildScrollToHighlightScript(id: Long): String {
    return """
        (function() {
            const mark = document.querySelector('mark[data-folium-highlight="$id"]');
            if (!mark) return false;
            $PAGING_JS
            reveal(mark, 1 / 3);
            return true;
        })();
    """.trimIndent()
}

/** Scrolls to a picture, counted from the chapter's start. Returns true if it was found. */
fun buildScrollToImageScript(ordinal: Int): String {
    return """
        (function() {
            const image = document.querySelectorAll('img, image')[$ordinal];
            if (!image) return false;
            $PAGING_JS
            reveal(image, 0);
            if (!paged) image.scrollIntoView();
            return true;
        })();
    """.trimIndent()
}
