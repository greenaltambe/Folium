package com.greenaltambe.folium.ui.reader

/**
 * Returns {"progress": 0 to 1, "snippet": "first words on screen"} for the page being shown.
 */
fun buildBookmarkScript(): String {
    return """
        (function() {
            $PAGING_JS
            const progress = progressNow();

            const blocks = 'p, li, h1, h2, h3, h4, h5, h6, blockquote, dd, div';
            // the first innermost block with text that is still on screen
            const first = Array.from(document.querySelectorAll(blocks)).find(e =>
                !e.querySelector(blocks)
                    && e.textContent.trim()
                    && (paged
                        // some part of it is on this page
                        ? Array.from(e.getClientRects()).some(r => r.right > 16 && r.left < pageWidth)
                        : e.getBoundingClientRect().bottom > 16)
            );
            const snippet = first
                ? first.textContent.replace(/\s+/g, ' ').trim().slice(0, 140)
                : '';
            return { progress: progress, snippet: snippet };
        })();
    """.trimIndent()
}

/**
 * Where the page is scrolled to, cheap enough to run while scrolling:
 * {"progress": 0 to 1, "halfScreen": half the screen's height in the same 0 to 1 units}.
 */
fun buildPagePositionScript(): String {
    return """
        (function() {
            $PAGING_JS
            if (paged) {
                const count = pageCount();
                return {
                    progress: progressNow(),
                    halfScreen: count > 1 ? 0.5 / (count - 1) : 1,
                    screen: Math.min(count, pageNow() + 1),
                    screens: count
                };
            }
            const maxScroll = scroller.scrollHeight - window.innerHeight;
            // a page too short to scroll is one screen: everything on it is "here"
            if (maxScroll <= 0) return { progress: 0, halfScreen: 1, screen: 1, screens: 1 };
            const screens = Math.ceil(maxScroll / window.innerHeight - 0.01) + 1;
            return {
                screen: scroller.scrollTop >= maxScroll - 1 ? screens
                    : Math.min(screens, Math.floor(scroller.scrollTop / window.innerHeight + 0.01) + 1),
                screens: screens,
                progress: scroller.scrollTop / maxScroll,
                halfScreen: window.innerHeight / 2 / maxScroll
            };
        })();
    """.trimIndent()
}
