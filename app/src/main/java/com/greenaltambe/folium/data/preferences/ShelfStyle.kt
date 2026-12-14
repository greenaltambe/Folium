package com.greenaltambe.folium.data.preferences

/** What the bookcase is made of. [AUTO] is light wood by day and dark wood with a dark theme. */
enum class ShelfStyle(val label: String) {
    AUTO("Auto"), WOOD("Wood"), DARK_WOOD("Dark wood")
}

/** Light or dark for the app around the books. [BLACK] is dark on a true black. */
enum class AppTheme(val label: String) {
    SYSTEM("System"), LIGHT("Light"), DARK("Dark"), BLACK("Black")
}
