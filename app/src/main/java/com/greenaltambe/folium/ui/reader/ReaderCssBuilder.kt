package com.greenaltambe.folium.ui.reader

import android.net.Uri
import com.greenaltambe.folium.data.preferences.ReaderFonts
import com.greenaltambe.folium.data.preferences.ReaderPreferences
import org.json.JSONObject

// Extension function to convert int to css rgba
private fun Int.toCssRgba(): String {
    val alpha = (this ushr 24) and 0xFF
    val red = (this ushr 16) and 0xFF
    val green = (this ushr 8) and 0xFF
    val blue = this and 0xFF

    return "rgba($red, $green, $blue, ${alpha / 255.0})"
}

// rough perceived brightness, enough to tell a light page from a dark one
private fun Int.isLightColor(): Boolean {
    val red = (this shr 16) and 0xFF
    val green = (this shr 8) and 0xFF
    val blue = this and 0xFF
    return 0.299 * red + 0.587 * green + 0.114 * blue > 128
}

// build css for reader
// this css is built from reader preferences
// it is then injected to the webview reader
// a null preference emits no rule, so the epub's own style is preserved
fun buildReaderCss(preferences: ReaderPreferences): String {
    return buildString {

        // Register @font-face rules, only for the selected font. Bundled files are served from
        // the app's assets (/assets/), imported ones from its storage (/userfonts/).
        ReaderFonts.find(preferences.fontFamily)?.faces?.forEach { face ->
            val source =
                if (face.imported) "userfonts/${Uri.encode(face.path)}" else "assets/${face.path}"
            appendLine(
                """
                @font-face {
                    font-family: '${preferences.fontFamily}';
                    src: url('https://appassets.androidplatform.net/$source');
                    font-weight: ${face.weight};
                    font-style: ${face.style};
                    font-display: swap;
                }
                """.trimIndent()
            )
        }

        // Background override
        preferences.backgroundColor?.let { color ->
            appendLine(
                """
                html, body {
                    background: ${color.toCssRgba()} !important;
                }
                """.trimIndent()
            )
        }

        // With a theme picked, clear the book's own boxes (e.g. white divs or tables in dark mode)
        // so the page colour shows through. Pictures and drawings keep their backgrounds.
        if (preferences.backgroundColor != null) {
            appendLine(
                """
                body *:not(img):not(svg):not(svg *):not(video):not(canvas) {
                    background-color: transparent !important;
                }
                """.trimIndent()
            )
        }

        // Text colour override
        preferences.textColor?.let { color ->
            appendLine(
                """
                body, body * {
                    color: ${color.toCssRgba()} !important;
                }
                """.trimIndent()
            )
        }

        // Links: the rule above would make them look like plain text, so give them their own
        // colour, chosen to suit a light or a dark page
        preferences.backgroundColor?.let { background ->
            val link = if (background.isLightColor()) 0xFF1A5FB4.toInt() else 0xFF8AB4F8.toInt()
            appendLine(
                """
                body a[href], body a[href] * {
                    color: ${link.toCssRgba()} !important;
                }
                """.trimIndent()
            )
        }

        // Font family override
        preferences.fontFamily?.let { font ->
            // generic families must not be quoted, or they read as a specific font name
            val cssFont = when (font.lowercase()) {
                "serif", "sans-serif", "monospace", "cursive", "fantasy", "system-ui" -> font

                else -> "'${font.replace("'", "\\'")}'"
            }

            appendLine(
                """
                body, body * {
                    font-family: $cssFont !important;
                    font-optical-sizing: auto;
                }
                """.trimIndent()
            )
        }

        // Font weight override. The injection script marks the book's bold text, which is kept
        // heavier than the rest. Highlight and search marks inherit from the text around them.
        preferences.fontWeight?.let { weight ->
            appendLine(
                """
                body, body *:not([data-folium-bold]):not(mark) {
                    font-weight: $weight !important;
                }
                [data-folium-bold] {
                    font-weight: ${(weight + 300).coerceAtMost(900)} !important;
                }
                """.trimIndent()
            )
        }

        // Extra styles for all the text
        if (preferences.italic) {
            appendLine("body, body * { font-style: italic !important; }")
        }
        if (preferences.underline) {
            // on the body alone: the line carries through to the text inside it
            appendLine("body { text-decoration: underline !important; }")
        }
        if (preferences.textShadow) {
            // a faded copy of each element's own colour, so it shows on light and dark pages
            appendLine(
                "body, body * { text-shadow: 0.05em 0.07em 0.1em " +
                        "color-mix(in srgb, currentColor 45%, transparent) !important; }"
            )
        }

        // The book's own sizes, alignment and spacing set aside. These come before the reader's
        // choices below, which therefore still win.
        if (preferences.ignoreSizes) {
            appendLine(
                """
                body, body * { font-size: 1em !important; }
                body h1 { font-size: 1.6em !important; }
                body h2 { font-size: 1.4em !important; }
                body h3 { font-size: 1.2em !important; }
                body sup, body sub { font-size: 0.75em !important; }
                """.trimIndent()
            )
        }
        if (preferences.ignoreAlignment) {
            appendLine("body, body p, body div, body li, body blockquote, body h1, body h2, " +
                    "body h3, body h4 { text-align: start !important; }")
        }
        if (preferences.ignoreSpacing) {
            appendLine(
                """
                p { margin: 0 0 0.7em 0 !important; padding: 0 !important; text-indent: 0 !important; }
                div, section { margin-top: 0 !important; margin-bottom: 0 !important;
                    padding-top: 0 !important; padding-bottom: 0 !important; }
                """.trimIndent()
            )
        }
        // the empty lines are marked by the injection script
        if (preferences.trimBlankLines) {
            appendLine("[data-folium-blank] { display: none !important; }")
        }

        // Line height override
        preferences.lineHeight?.let { height ->
            appendLine(
                """
                body, body * {
                    line-height: $height !important;
                }
                """.trimIndent()
            )
        }

        // Letter spacing
        preferences.letterSpacing?.let { spacing ->
            appendLine(
                """
                body, body * {
                    letter-spacing: ${spacing}em !important;
                }
                """.trimIndent()
            )
        }

        // Paragraph spacing
        preferences.paragraphSpacing?.let { spacing ->
            appendLine(
                """
                p {
                    margin-bottom: ${spacing}em !important;
                }
                """.trimIndent()
            )
        }

        // First-line indentation
        preferences.firstLineIndent?.let { indent ->
            appendLine(
                """
                p {
                    text-indent: ${indent}em !important;
                }
                """.trimIndent()
            )
        }

        // Text alignment
        preferences.justify?.let { justify ->
            val alignment = if (justify) "justify" else "start"

            appendLine(
                """
                /* text the book centres or puts on the right (poems, headings) is left alone */
                p:not([data-folium-align]), div:not([data-folium-align]), li:not([data-folium-align]) {
                    text-align: $alignment !important;
                }
                """.trimIndent()
            )
        }

        // Hyphenation
        preferences.hyphenate?.let { enabled ->
            // "none" rather than "manual", which would still break at hyphens hidden in the text
            val value = if (enabled) "auto" else "none"

            appendLine(
                """
                body, body * {
                    -webkit-hyphens: $value !important;
                    hyphens: $value !important;
                }
                """.trimIndent()
            )
        }

        // Reader-controlled side margins. Top and bottom are applied around the WebView instead:
        // as body padding they would scroll away with the text.
        appendLine(
            """
            body {
                margin: 0 !important;
                padding:
                    0
                    ${preferences.marginRight}px
                    0
                    ${preferences.marginLeft}px !important;
            }
            """.trimIndent()
        )

        // Overflow protection
        appendLine(
            """
            *, *::before, *::after {
                box-sizing: border-box !important;
            }

            img, svg, video, canvas, figure {
                max-width: 100% !important;
                height: auto !important;
            }

            body {
                overflow-wrap: break-word !important;
            }

            pre {
                white-space: pre-wrap !important;
                max-width: 100% !important;
                overflow-wrap: anywhere !important;
            }

            table {
                max-width: 100% !important;
                display: block;
                overflow-x: auto;
            }
            """.trimIndent()
        )

        // Pages: the body is one screen tall and flows into columns a screen apart. The gap
        // between columns is the two side margins, so every page has the same ones.
        if (preferences.paged) {
            val sides = preferences.marginLeft + preferences.marginRight
            appendLine(
                """
                html {
                    height: 100vh !important;
                    width: auto !important;
                    margin: 0 !important;
                    padding: 0 !important;
                    overflow: hidden !important;
                }

                body {
                    position: relative !important;
                    overflow: hidden !important;
                    height: 100vh !important;
                    min-height: 0 !important;
                    width: 100vw !important;
                    max-width: none !important;
                    column-width: calc(100vw - ${sides}px) !important;
                    column-gap: ${sides}px !important;
                    column-fill: auto !important;
                }

                img, svg, video, canvas {
                    max-height: 100vh !important;
                    object-fit: contain;
                    break-inside: avoid;
                }
                """.trimIndent()
            )
        }
    }
}

// This is the js that will do the actual job of injecting css into the webview
// it is an iife so it can be called from javascript
fun buildStyleInjectionScript(css: String, languageTag: String, paged: Boolean): String {
    val safeCss = JSONObject.quote(css)
    val safeLanguageTag = JSONObject.quote(languageTag)

    return """
        (function() {
            const root = document.documentElement;

            if (
                root &&
                !root.hasAttribute('lang') &&
                $safeLanguageTag.length > 0
            ) {
                root.setAttribute('lang', $safeLanguageTag);
            }

            let style = document.getElementById('folium-reader-style');

            if (!style) {
                // before our css exists, note which blocks the book itself centres or
                // right-aligns (this includes text inheriting it), so alignment skips them
                document.querySelectorAll('p, div, li').forEach(function(element) {
                    if (/center|right|end/.test(getComputedStyle(element).textAlign)) {
                        element.setAttribute('data-folium-align', '');
                    }
                });

                // and which text it makes bold, so a chosen weight does not flatten it
                document.querySelectorAll('body *').forEach(function(element) {
                    if (parseInt(getComputedStyle(element).fontWeight, 10) >= 600) {
                        element.setAttribute('data-folium-bold', '');
                    }
                });

                // empty paragraphs and doubled line breaks, for those who have them removed.
                // Anything a link may point to is left alone
                document.querySelectorAll('p, div').forEach(function(element) {
                    if (!element.textContent.trim() && !element.id && !element.querySelector(
                        'img, svg, image, video, audio, canvas, table, hr, math, iframe, [id], [name]'
                    )) {
                        element.setAttribute('data-folium-blank', '');
                    }
                });
                document.querySelectorAll('br').forEach(function(element) {
                    let before = element.previousSibling;
                    while (before && before.nodeType === 3 && !before.textContent.trim()) {
                        before = before.previousSibling;
                    }
                    if (before && before.localName === 'br') {
                        element.setAttribute('data-folium-blank', '');
                    }
                });

                style = document.createElement('style');
                style.id = 'folium-reader-style';
                (document.head || root).appendChild(style);
            }

            style.textContent = $safeCss;
            const counted = document.getElementById('folium-end');
            if (counted) counted.remove(); // new styles, new pages

            root.toggleAttribute('data-folium-paged', $paged);
            if (!$paged) {
                if (document.body) document.body.scrollLeft = 0;
            }

            // a new screen size moves the columns: stay at the same place in the chapter
            if (!window.foliumResizes) {
                window.foliumResizes = true;
                window.addEventListener('resize', function() {
                    $PAGING_JS
                    forgetPages();
                    if (paged) goToProgress(window.foliumAt || 0);
                });
                // fonts and pictures that arrive late move the text too
                const recount = function() {
                    const end = document.getElementById('folium-end');
                    if (end) end.remove();
                };
                document.fonts.addEventListener('loadingdone', recount);
                document.addEventListener('load', recount, true);
                // dragging a selection's handle near an edge makes the WebView scroll to the
                // next page over, taking the selection with it: the page is put back
                document.addEventListener('scroll', function() {
                    $PAGING_JS
                    if (!paged || window.foliumPage === undefined) return;
                    if (window.getSelection().isCollapsed) return;
                    const left = window.foliumPage * pageWidth;
                    if (Math.abs(scroller.scrollLeft - left) > 1) scroller.scrollLeft = left;
                }, true);
            }
        })();
    """.trimIndent()
}

fun buildReadProgressScript(): String {
    return """
        (function() {
            $PAGING_JS
            return progressNow();
        })();
    """.trimIndent()
}

// returns the book chapter to the progress it was previously
fun buildRestoreProgressScript(progress: Double): String {
    val safeProgress = progress.coerceIn(0.0, 1.0)

    return """
        (function() {
            $PAGING_JS
            goToProgress($safeProgress);
        })();
    """.trimIndent()
}

fun buildScrollToFragmentScript(fragment: String): String {
    val safeFragment = JSONObject.quote(fragment)

    return """
        (function() {
            const target = document.getElementById($safeFragment);

            if (target) {
                $PAGING_JS
                if (paged) reveal(target, 0); else target.scrollIntoView();
                return true;
            }

            return false;
        })();
    """.trimIndent()
}
