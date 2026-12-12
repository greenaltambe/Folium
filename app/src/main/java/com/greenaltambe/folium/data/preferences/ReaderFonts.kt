package com.greenaltambe.folium.data.preferences

data class FontFaceSpec(
    val path: String, // under assets/, e.g. "fonts/lora/Lora-Variable.ttf"; a file name if imported
    val weight: String,    // "400 700" for a variable font, "400" or "700" for a static one
    val style: String,     // "normal" or "italic"
    val imported: Boolean = false, // added by the user, not bundled
)

/** A font: the CSS family name plus the files that make it up. */
data class ReaderFont(
    val cssName: String,
    val faces: List<FontFaceSpec>,
)

/** The fonts bundled in assets/fonts ([all]), and the ones the user added ([imported]). */
object ReaderFonts {
    private fun variable(dir: String, base: String, weight: String) = listOf(
        FontFaceSpec("fonts/$dir/$base-Variable.ttf", weight, "normal"),
        FontFaceSpec("fonts/$dir/$base-Italic-Variable.ttf", weight, "italic"),
    )

    val all: List<ReaderFont> = listOf(
        ReaderFont("Literata", variable("literata", "Literata", "200 900")),
        ReaderFont("Lora", variable("lora", "Lora", "400 700")),
        ReaderFont("Merriweather", variable("merriweather", "Merriweather", "300 900")),
        ReaderFont("Source Sans 3", variable("source-sans-3", "SourceSans3", "200 900")),
        ReaderFont("Source Serif 4", variable("source-serif-4", "SourceSerif4", "200 900")),
        ReaderFont(
            "Atkinson Hyperlegible", listOf(
                FontFaceSpec("fonts/atkinson/AtkinsonHyperlegible-Regular.ttf", "400", "normal"),
                FontFaceSpec("fonts/atkinson/AtkinsonHyperlegible-Italic.ttf", "400", "italic"),
                FontFaceSpec("fonts/atkinson/AtkinsonHyperlegible-Bold.ttf", "700", "normal"),
                FontFaceSpec("fonts/atkinson/AtkinsonHyperlegible-BoldItalic.ttf", "700", "italic"),
            )
        ),
    )

    /** Kept up to date by [FontRepository]. */
    @Volatile
    var imported: List<ReaderFont> = emptyList()

    fun find(cssName: String?): ReaderFont? =
        all.firstOrNull { it.cssName == cssName } ?: imported.firstOrNull { it.cssName == cssName }
}
