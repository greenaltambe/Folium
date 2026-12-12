package com.greenaltambe.folium.ui.reader

/*
 * JavaScript shared by search and highlights. Both need to talk about a position in a chapter
 * independently of its markup, so they use the chapter's plain text.
 */

/**
 * Defines pageText(), returning {text, from}: the chapter as plain text, and for each character
 * the [node, offset] it came from (node is null for a space added between blocks).
 * It matches chapterText() on the Kotlin side.
 *
 * Also defines wrapRange(from, start, end, decorate), which puts <mark> elements around the
 * characters start until end and calls decorate on each. Returns the first mark, or null.
 */
internal val PAGE_TEXT_JS = """
    const block = /^(p|div|br|li|ul|ol|h[1-6]|blockquote|tr|td|th|table|section|aside|article|header|footer|nav|figure|figcaption|dd|dt|dl|hr|pre|body)$/i;
    const pageText = () => {
        let text = '';
        const from = [];
        const add = (c, node, offset) => {
            if (c === ' ' && (!text || text.endsWith(' '))) return;
            text += c;
            from.push([node, offset]);
        };
        const visit = node => {
            if (node.nodeType === 3) {
                for (let i = 0; i < node.data.length; i++) {
                    let c = node.data[i];
                    if (c === '­') continue;
                    if (/\s/.test(c)) c = ' ';
                    else if (c === '’' || c === '‘') c = "'";
                    else if (c === '“' || c === '”') c = '"';
                    add(c, node, i);
                }
            } else if (node.nodeType === 1 && !/^(script|style)$/i.test(node.localName)) {
                const isBlock = block.test(node.localName);
                if (isBlock) add(' ', null, 0);
                node.childNodes.forEach(visit);
                if (isBlock) add(' ', null, 0);
            }
        };
        visit(document.body);
        return { text: text, from: from };
    };
    const wrapRange = (from, start, end, decorate) => {
        // a range can run across several text nodes: wrap the part inside each one
        const parts = new Map();
        for (let i = start; i < Math.min(end, from.length); i++) {
            const [node, offset] = from[i];
            if (!node) continue;
            const part = parts.get(node) || [offset, offset + 1];
            part[1] = offset + 1;
            parts.set(node, part);
        }
        let first = null;
        parts.forEach(([a, b], node) => {
            if (!node.data.trim()) return; // only layout whitespace
            const range = document.createRange();
            range.setStart(node, a);
            range.setEnd(node, b);
            const mark = document.createElementNS('http://www.w3.org/1999/xhtml', 'mark');
            decorate(mark);
            range.surroundContents(mark);
            first = first || mark;
        });
        return first;
    };
    const removeMarks = attribute => {
        document.querySelectorAll('mark[' + attribute + ']').forEach(mark => {
            const parent = mark.parentNode;
            while (mark.firstChild) parent.insertBefore(mark.firstChild, mark);
            parent.removeChild(mark);
            parent.normalize();
        });
    };
""".trimIndent()
