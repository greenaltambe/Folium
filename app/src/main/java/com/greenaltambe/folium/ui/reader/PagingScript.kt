package com.greenaltambe.folium.ui.reader

/*
 * Pages mode lays the chapter out in columns one screen wide, side by side, inside the body, and
 * moves between them by scrolling the body sideways. The document itself stays one screen wide:
 * if it overflowed, the WebView would zoom out to fit it and let the reader drag it about.
 * Whichever way the reader swipes, the pages are the same.
 */

/** Helpers for the scripts that need to know where the page is, in either mode. */
internal const val PAGING_JS = """
    const paged = document.documentElement.hasAttribute('data-folium-paged');
    const scroller = paged ? document.body
        : document.scrollingElement || document.documentElement;
    const pageWidth = window.visualViewport ? window.visualViewport.width : window.innerWidth;

    // Counts the pages, and keeps the last one reachable with an empty marker at its far end.
    // Counting lays the whole chapter out again, so the marker remembers the answer until
    // something that moves the text removes it.
    function pageCount() {
        let end = document.getElementById('folium-end');
        if (end && end.dataset.pages) return Number(end.dataset.pages);
        if (!end) {
            end = document.createElement('div');
            end.id = 'folium-end';
            document.body.appendChild(end);
        }
        const left = scroller.scrollLeft;
        end.style.cssText = 'display: none';
        const count = Math.max(1, Math.ceil((scroller.scrollWidth - 2) / pageWidth));
        end.style.cssText = 'position: absolute; top: 0; width: 1px; height: 1px; left: ' +
            (count * pageWidth - 1) + 'px';
        end.dataset.pages = count;
        scroller.scrollLeft = left;
        return count;
    }

    function forgetPages() {
        const end = document.getElementById('folium-end');
        if (end) end.remove();
    }

    const pageNow = () => Math.round(scroller.scrollLeft / pageWidth);

    function goToPage(page) {
        const count = pageCount();
        const target = Math.max(0, Math.min(count - 1, page));
        window.foliumPage = target; // where the page is held while text is selected
        scroller.scrollLeft = target * pageWidth;
        window.foliumAt = count > 1 ? target / (count - 1) : 0; // kept for when the size changes
    }

    // 0 to 1 through the chapter
    function progressNow() {
        if (paged) {
            const count = pageCount();
            return count > 1 ? Math.min(1, pageNow() / (count - 1)) : 0;
        }
        const maxScroll = scroller.scrollHeight - window.innerHeight;
        return maxScroll > 0 ? scroller.scrollTop / maxScroll : 0;
    }

    function goToProgress(progress) {
        if (paged) {
            goToPage(Math.round(progress * (pageCount() - 1)));
            return;
        }
        const maxScroll = scroller.scrollHeight - window.innerHeight;
        scroller.scrollTop = maxScroll > 0 ? maxScroll * progress : 0;
    }

    // brings an element into view: its page, or a third of the way down the screen
    function reveal(element, fraction) {
        const box = element.getClientRects()[0] || element.getBoundingClientRect();
        if (paged) {
            goToPage(Math.floor((box.left + scroller.scrollLeft + 1) / pageWidth));
        } else {
            scroller.scrollTop += box.top - window.innerHeight * fraction;
        }
    }
"""

/**
 * How many pages the styled chapter makes, or -1 while its fonts or pictures are still arriving.
 */
fun buildCountPagesScript(): String {
    return """
        (function() {
            $PAGING_JS
            document.body.offsetHeight; // laying out is what asks for the fonts
            if (document.fonts.status !== 'loaded' ||
                Array.from(document.images).some(image => !image.complete)) return -1;
            forgetPages();
            return pageCount();
        })();
    """.trimIndent()
}

/** Turns one page on (1) or back (-1). Returns false at the first or last page of the chapter. */
fun buildTurnPageScript(step: Int): String {
    return """
        (function() {
            $PAGING_JS
            const target = pageNow() + $step;
            if (target < 0 || target >= pageCount()) return false;
            goToPage(target);
            return true;
        })();
    """.trimIndent()
}

/** Scroll mode: moves most of a screen on or back. False at the chapter's ends. */
fun buildScrollScreenScript(step: Int): String {
    return """
        (function() {
            const page = document.scrollingElement;
            const end = page.scrollHeight - window.innerHeight;
            if ($step > 0 ? page.scrollTop >= end - 2 : page.scrollTop <= 2) return false;
            window.scrollBy({ top: $step * window.innerHeight * 0.9, behavior: 'smooth' });
            return true;
        })();
    """.trimIndent()
}
