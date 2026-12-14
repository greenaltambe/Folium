package com.greenaltambe.folium.ui.reader

import com.greenaltambe.folium.data.db.Highlight
import org.json.JSONArray

/** Redraws the chapter's highlights. */
fun buildApplyHighlightsScript(highlights: List<Highlight>, colors: List<Int>): String {
    // last first: wrapping splits a text node, which leaves the earlier positions valid
    val ranges = JSONArray(
        highlights.sortedByDescending { it.start }.map {
            val color = colors[it.color.coerceIn(colors.indices)]
            JSONArray(listOf(it.id, it.start, it.end, cssColor(color)))
        }
    )

    return """
        (function() {
            $PAGE_TEXT_JS
            removeMarks('data-folium-highlight');
            const ranges = $ranges;
            if (!ranges.length) return;
            const from = pageText().from;
            ranges.forEach(([id, start, end, color]) => {
                wrapRange(from, start, end, mark => {
                    mark.setAttribute('data-folium-highlight', id);
                    mark.style.setProperty('background-color', color, 'important');
                    mark.style.setProperty('color', 'inherit', 'important');
                });
            });
        })();
    """.trimIndent()
}

private fun cssColor(argb: Int): String {
    val alpha = (argb ushr 24) / 255.0
    return "rgba(${(argb shr 16) and 0xFF}, ${(argb shr 8) and 0xFF}, ${argb and 0xFF}, $alpha)"
}

/**
 * Returns {start, end, text, lower} for the selected text (and clears the selection), or null.
 * lower is true when the selection is in the lower half of the screen.
 */
fun buildReadSelectionScript(): String {
    return """
        (function() {
            $PAGE_TEXT_JS
            const selection = window.getSelection();
            if (!selection.rangeCount || selection.isCollapsed) return null;
            const range = selection.getRangeAt(0);
            const page = pageText();
            let start = -1;
            let end = -1;
            page.from.forEach(([node, offset], i) => {
                // the character is selected when both of its edges are inside the selection
                if (node && range.isPointInRange(node, offset) && range.isPointInRange(node, offset + 1)) {
                    if (start < 0) start = i;
                    end = i + 1;
                }
            });
            if (start < 0) return null;
            while (start < end && page.text[start] === ' ') start++;
            while (end > start && page.text[end - 1] === ' ') end--;
            if (start === end) return null;
            const box = range.getBoundingClientRect();
            const lower = box.top + box.height / 2 > window.innerHeight / 2;
            selection.removeAllRanges();
            return { start: start, end: end, text: page.text.slice(start, end), lower: lower };
        })();
    """.trimIndent()
}

/**
 * What was tapped at a point (in CSS pixels): a highlight's id, a picture's address, or null.
 * Small pictures are ornaments, linked ones are followed, and SVG files cannot be shown enlarged.
 */
fun buildHighlightAtScript(x: Float, y: Float): String {
    return """
        (function() {
            const element = document.elementFromPoint($x, $y);
            const mark = element && element.closest('mark[data-folium-highlight]');
            if (mark) return Number(mark.getAttribute('data-folium-highlight'));

            const picture = element && element.closest('img, image');
            if (!picture || picture.closest('a[href]')) return null;
            const box = picture.getBoundingClientRect();
            if (box.width < 64 || box.height < 64) return null;
            // <img src>, or <image href> inside an svg (often the cover)
            const source = picture.currentSrc || picture.getAttribute('href') ||
                picture.getAttribute('xlink:href');
            if (!source) return null;
            const address = new URL(source, location.href).href;
            return /\.svg(\?|#|$)/i.test(address) || !address.includes('/book/') ? null : address;
        })();
    """.trimIndent()
}

/**
 * Returns {word, sentence} for the passage from [start] to [end] of the chapter's text, or for
 * the selected text when those are null. The sentence is "" when the passage cannot be placed.
 */
fun buildWordContextScript(start: Int? = null, end: Int? = null): String {
    return """
        (function() {
            $PAGE_TEXT_JS
            const page = pageText();
            const text = page.text;
            const selection = window.getSelection();
            let start = ${start ?: -1};
            let end = ${end ?: -1};
            let word = start < 0 ? selection.toString() : text.slice(start, end);
            if (start < 0 && selection.rangeCount && !selection.isCollapsed) {
                const range = selection.getRangeAt(0);
                page.from.forEach(([node, offset], i) => {
                    if (node && range.isPointInRange(node, offset) && range.isPointInRange(node, offset + 1)) {
                        if (start < 0) start = i;
                        end = i + 1;
                    }
                });
            }
            if (start < 0) return { word: word, sentence: '' };
            // out to the stops either side, and no further than a few lines
            const stop = /[.!?…]/;
            let a = start;
            while (a > 0 && start - a < 200 && !stop.test(text[a - 1])) a--;
            let b = end;
            while (b < text.length && b - end < 200 && !stop.test(text[b - 1])) b++;
            while (b < text.length && /["')\]]/.test(text[b])) b++;
            return { word: word, sentence: text.slice(a, b).replace(/^["')\]\s]+/, '').trim() };
        })();
    """.trimIndent()
}
