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
    // set for a looked-up word: [query] is then found inside this sentence, whatever its case
    val sentence: String? = null,
)

/**
 * Removes any earlier highlight, then (if there is a [target]) highlights that match and scrolls
 * to it. Returns true if it was found.
 */
fun buildShowMatchScript(target: SearchTarget?): String {
    val query = JSONObject.quote(target?.query.orEmpty())
    val ordinal = target?.ordinal ?: 0

    val sentence = target?.sentence?.let(JSONObject::quote) ?: "null"

    return """
        (function() {
            $PAGE_TEXT_JS
            removeMarks('data-folium-match');
            const query = $query;
            if (!query) return false;

            const page = pageText();
            const text = page.text;
            const sentence = $sentence;
            let at = -1;
            let length = query.length;
            if (sentence === null) {
                for (let n = 0; n <= $ordinal; n++) {
                    const next = text.indexOf(query, at < 0 ? 0 : at + query.length);
                    if (next < 0) break;
                    at = next;
                }
            } else {
                // the word was tidied when it was saved: plain apostrophes, no soft hyphens
                const plain = s => s.replace(/[‘’ʼ]/g, "'").replace(/[‐‑]/g, '-').toLowerCase();
                const letters = Array.from(plain(query)).map(c => c === ' ' ? '\\s+'
                    : c.replace(/[.*+?^${'$'}{}()|[\]\\\/]/, '\\${'$'}&')).join('\u00AD?');
                const whole = new RegExp(
                    '(?<![\\p{L}\\p{N}])' + letters + '(?![\\p{L}\\p{N}])', 'u');
                const from = sentence ? text.indexOf(sentence) : 0;
                const found = from < 0 ? null : whole.exec(plain(text.slice(from)));
                if (found) {
                    at = from + found.index;
                    length = found[0].length;
                }
            }
            if (at < 0) return false;

            const first = wrapRange(page.from, at, at + length, mark => {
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
