package com.greenaltambe.folium.ui.reader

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

// build css for reader
// this css is built from reader preferences
// it is then injected to the webview reader
fun buildReaderCss(preferences: ReaderPreferences): String {
    val background = preferences.backgroundColor.toCssRgba()
    val text = preferences.textColor.toCssRgba()

    val alignment = if (preferences.justify) "justify" else "start"
    val hyphenation = if (preferences.hyphenate) "auto" else "manual"

    return """
        html, body {
            background: $background !important;
        }

        body {
            padding:
                ${preferences.marginTop}px
                ${preferences.marginRight}px
                ${preferences.marginBottom}px
                ${preferences.marginLeft}px !important;

            overflow-wrap: break-word !important;
        }

        body, body * {
            color: $text !important;
            font-family: '${preferences.fontFamily}' !important;
            line-height: ${preferences.lineHeight} !important;
        }

        p, div, li {
            text-align: $alignment !important;
            hyphens: $hyphenation !important;
        }

        p {
            margin-bottom: ${preferences.paragraphSpacing}em !important;
            text-indent: ${preferences.firstLineIndent}em !important;
        }

        *, *::before, *::after {
            box-sizing: border-box !important;
        }

        img, svg, video, canvas, figure {
            max-width: 100% !important;
            height: auto !important;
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
}

// This is the js that will do the actual job of injecting css into the webview
// it is an iife so it can be called from javascript
fun buildStyleInjectionScript(css: String, languageTag: String): String {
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
                style = document.createElement('style');
                style.id = 'folium-reader-style';
                (document.head || root).appendChild(style);
            }

            style.textContent = $safeCss;
        })();
    """.trimIndent()
}