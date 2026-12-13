package com.greenaltambe.folium.ui.reader

/**
 * The chapter's sentences as {all: [start, end, text], first}, in the positions of pageText().
 * first is the one at the top of the screen, or the next after it.
 */
fun buildSentencesScript(): String {
    return """
        (function() {
            $PAGING_JS
            $PAGE_TEXT_JS
            const page = pageText();
            const text = page.text;
            const sentences = [];
            let start = 0;
            const close = end => {
                let a = start, b = end;
                while (a < b && text[a] === ' ') a++;
                while (b > a && text[b - 1] === ' ') b--;
                // a row of asterisks and the like is not something to say
                if (/[\p{L}\p{N}]/u.test(text.slice(a, b))) sentences.push([a, b, text.slice(a, b)]);
                start = end;
            };
            for (let i = 0; i < text.length; i++) {
                if (page.from[i][0] === null) {
                    close(i); // a new paragraph ends a sentence
                } else if ('.!?…'.indexOf(text[i]) >= 0) {
                    let j = i + 1;
                    while (j < text.length && '.!?…"\')]»'.indexOf(text[j]) >= 0) j++;
                    const title = /(^| )(Mr|Mrs|Ms|Dr|St|Prof|Sr|Jr)$/.test(text.slice(Math.max(0, i - 6), i));
                    if ((j >= text.length || text[j] === ' ') && !title) {
                        close(j);
                        i = j - 1;
                    }
                } else if (i - start > 600 && text[i] === ' ') {
                    close(i);
                }
            }
            close(text.length);

            // the first whose end has not already gone by
            const seen = ([a, b]) => {
                const [node, offset] = page.from[b - 1];
                if (!node) return false;
                const range = document.createRange();
                range.setStart(node, offset);
                range.setEnd(node, offset + 1);
                const box = range.getBoundingClientRect();
                return paged ? box.left >= 0 : box.bottom > 0;
            };
            return { all: sentences, first: Math.max(0, sentences.findIndex(seen)) };
        })();
    """.trimIndent()
}

/**
 * Marks the sentence being read; a negative start only unmarks. The page goes to it when [follow]
 * is asked for, or when the one before was still on the screen: a reader who has turned elsewhere
 * is not dragged back.
 */
fun buildSpeakingScript(start: Int, end: Int, follow: Boolean = true, lowest: Float = 0.85f): String {
    return """
        (function() {
            $PAGING_JS
            $PAGE_TEXT_JS
            const onScreen = box => paged ? box.right > 0 && box.left < pageWidth
                : box.bottom > 0 && box.top < window.innerHeight;
            const before = Array.from(document.querySelectorAll('mark[data-folium-speaking]'));
            const go = $follow || !before.length ||
                before.some(mark => Array.from(mark.getClientRects()).some(onScreen));
            removeMarks('data-folium-speaking');
            if ($start < 0) return;
            const mark = wrapRange(pageText().from, $start, $end, mark => {
                mark.setAttribute('data-folium-speaking', '');
                mark.style.setProperty('background-color', 'rgba(255, 193, 7, 0.35)', 'important');
                mark.style.setProperty('color', 'inherit', 'important');
            });
            if (!mark) return;
            const marks = Array.from(document.querySelectorAll('mark[data-folium-speaking]'));
            const box = mark.getClientRects()[0];
            if (!box) return;
            // one that runs over from the page before is left where the reader sees it
            const away = paged ? !marks.some(part => Array.from(part.getClientRects()).some(onScreen))
                : box.top < 0 || box.bottom > window.innerHeight * $lowest;
            if (away && go) reveal(mark, 0.3);
        })();
    """.trimIndent()
}
