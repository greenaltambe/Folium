package com.greenaltambe.folium.data.preferences

import kotlinx.serialization.Serializable

/** One setting as a backup keeps it: its name, what kind of value it is, and the value. */
@Serializable
data class SavedSetting(val name: String, val type: String, val value: String)

/** Null for a kind of value that is not kept. */
fun savedSetting(name: String, value: Any?): SavedSetting? {
    val type = when (value) {
        is Boolean -> "boolean"
        is Int -> "int"
        is Long -> "long"
        is Float -> "float"
        is Double -> "double"
        is String -> "string"
        else -> return null
    }
    return SavedSetting(name, type, value.toString())
}
