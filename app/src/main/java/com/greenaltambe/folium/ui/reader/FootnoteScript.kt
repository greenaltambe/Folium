package com.greenaltambe.folium.ui.reader

import org.json.JSONObject

/**
 * Decides whether a tapped link points at a footnote, and if so returns {"note": "its text"}.
 * Returns null for any other link, which should then be followed as usual.
 *
 * It runs in the page: it reads the target file (served by the asset loader) without showing it.
 */
fun buildFootnoteScript(url: String): String {
    val safeUrl = JSONObject.quote(url)

    return """
        (function() {
            try {
                const url = new URL($safeUrl);
                const id = decodeURIComponent(url.hash.slice(1));
                const link = Array.from(document.querySelectorAll('a[href]'))
                    .find(a => a.href === url.href);
                if (!id || !link) return null;

                // read the target file; this page itself needs no request
                let doc = document;
                if (url.pathname !== location.pathname) {
                    const request = new XMLHttpRequest();
                    request.open('GET', url.pathname, false);
                    request.send();
                    if (request.status !== 200) return null;
                    const parser = new DOMParser();
                    doc = parser.parseFromString(request.responseText, 'application/xhtml+xml');
                    if (doc.getElementsByTagName('parsererror').length) {
                        doc = parser.parseFromString(request.responseText, 'text/html');
                    }
                }
                let note = doc.getElementById(id);
                if (!note) return null;

                const kind = e => (e.getAttribute('epub:type') || '') + ' ' + (e.getAttribute('role') || '');
                const saysNote = e => /(^|\s|-)(footnote|endnote|rearnote)(\s|$)/.test(kind(e));
                const marker = /^\s*[\[(]?(\d{1,4}|[*†‡§]+)[\])]?\s*$/;

                // the id is often on a tiny anchor inside (or just before) the note's paragraph
                const blocks = 'aside, li, p, dd, div, section, tr';
                if (!saysNote(note)) {
                    let block = note.closest(blocks);
                    if (block && !block.textContent.trim()) block = block.nextElementSibling;
                    if (!block && note.nextElementSibling) block = note.nextElementSibling;
                    if (!block) return null;
                    note = block;
                }

                // books that mark their notes are easy; otherwise it has to look like a
                // raised or bracketed number
                const marked = /noteref/.test(kind(link)) || saysNote(note);
                const raised = link.closest('sup') || link.querySelector('sup')
                    || getComputedStyle(link).verticalAlign === 'super';
                const bracketed = /^\s*\[.+\]\s*$/.test(link.textContent);
                if (!marked && !(marker.test(link.textContent) && (raised || bracketed))) return null;

                // drop the note's own number and "back" arrows
                const copy = note.cloneNode(true);
                copy.querySelectorAll('a').forEach(a => {
                    if (marker.test(a.textContent) || /^\s*[↩↑^⏎]︎?\s*$/.test(a.textContent)) a.remove();
                });
                const paragraphs = Array.from(copy.querySelectorAll('p, li'));
                const parts = paragraphs.length ? paragraphs : [copy];
                const text = parts
                    .map(e => e.textContent.replace(/\s+/g, ' ').trim())
                    .filter(t => t)
                    .join('\n\n')
                    .replace(/^[.):\]\s]+/, ''); // left over from the removed number

                // something very long is a section, not a note
                if (!text || (!marked && text.length > 3000)) return null;
                return { note: text };
            } catch (e) {
                return null;
            }
        })();
    """.trimIndent()
}
