package com.greenaltambe.folium.data.preferences

import org.json.JSONObject

/** How the reading ruler looks. */
enum class RulerStyle(val label: String) {
    WINDOW("Window"), // the line is clear, the rest dimmed
    TINT("Tint"), // a coloured band over the line
    FRAME("Frame"), // a solid ruler with a slot in it
    LINE("Underline"),
}

/** What tapping the ruler does: its upper half goes back, its lower half on. */
enum class RulerTap(val label: String) {
    NONE("Nothing special"),
    RULER("Moves the ruler"),
    PAGE("Moves the text"),
}

/** Helps for reading that neither restyle the text nor belong to a tap or the status bar. */
data class ReadingPreferences(
    val keepAwake: Boolean = true,
    val brightnessSwipe: Boolean = false, // up and down along the left edge
    val brightness: Float = PHONE_BRIGHTNESS, // 0.01 to 1 while reading
    val breakReminder: Boolean = false,
    val breakMinutes: Int = 30, // of reading before a break
    val breakSeconds: Int = 60, // that the break lasts
    val ruler: Boolean = false,
    val rulerHeight: Int = 56, // dp
    val rulerAt: Float = 0.4f, // how far down the screen its middle is
    val rulerStyle: RulerStyle = RulerStyle.WINDOW,
    val rulerColor: Int = 0, // 0 = grey, the fixed colours, then the custom one
    val rulerCustomColor: Int = 0xFF7E57C2.toInt(),
    val rulerStrength: Int = 30, // percent, of the tint or the frame
    val rulerDim: Int = 20, // percent, of the rest of the page
    val rulerTap: RulerTap = RulerTap.NONE,
    val scrollSpeed: Int = 4, // of auto scroll, 1 to 15
    val speechRate: Float = 1f,
    val speechPitch: Float = 1f,
) {
    fun toJson(): String = JSONObject().apply {
        put("keepAwake", keepAwake)
        put("brightnessSwipe", brightnessSwipe)
        put("brightness", brightness.toDouble())
        put("breakReminder", breakReminder)
        put("breakMinutes", breakMinutes)
        put("breakSeconds", breakSeconds)
        put("ruler", ruler)
        put("rulerHeight", rulerHeight)
        put("rulerAt", rulerAt.toDouble())
        put("rulerStyle", rulerStyle.name)
        put("rulerColor", rulerColor)
        put("rulerCustomColor", rulerCustomColor)
        put("rulerStrength", rulerStrength)
        put("rulerDim", rulerDim)
        put("rulerTap", rulerTap.name)
        put("scrollSpeed", scrollSpeed)
        put("speechRate", speechRate.toDouble())
        put("speechPitch", speechPitch.toDouble())
    }.toString()

    companion object {
        const val PHONE_BRIGHTNESS = -1f // leave it to the phone

        /** Anything missing or unreadable keeps its default. */
        fun fromJson(text: String?): ReadingPreferences {
            val defaults = ReadingPreferences()
            val json = text?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return defaults
            fun float(key: String, fallback: Float) =
                json.optDouble(key, fallback.toDouble()).toFloat()
            return ReadingPreferences(
                keepAwake = json.optBoolean("keepAwake", defaults.keepAwake),
                brightnessSwipe = json.optBoolean("brightnessSwipe", defaults.brightnessSwipe),
                brightness = float("brightness", defaults.brightness),
                breakReminder = json.optBoolean("breakReminder", defaults.breakReminder),
                breakMinutes = json.optInt("breakMinutes", defaults.breakMinutes),
                breakSeconds = json.optInt("breakSeconds", defaults.breakSeconds),
                ruler = json.optBoolean("ruler", defaults.ruler),
                rulerHeight = json.optInt("rulerHeight", defaults.rulerHeight),
                rulerAt = float("rulerAt", defaults.rulerAt),
                rulerStyle = RulerStyle.entries.firstOrNull { it.name == json.optString("rulerStyle") }
                    ?: defaults.rulerStyle,
                rulerColor = json.optInt("rulerColor", defaults.rulerColor),
                rulerCustomColor = json.optInt("rulerCustomColor", defaults.rulerCustomColor),
                rulerStrength = json.optInt("rulerStrength", defaults.rulerStrength),
                rulerDim = json.optInt("rulerDim", defaults.rulerDim),
                rulerTap = RulerTap.entries.firstOrNull { it.name == json.optString("rulerTap") }
                    ?: defaults.rulerTap,
                scrollSpeed = json.optInt("scrollSpeed", defaults.scrollSpeed),
                speechRate = float("speechRate", defaults.speechRate),
                speechPitch = float("speechPitch", defaults.speechPitch),
            )
        }
    }
}
