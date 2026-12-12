package com.greenaltambe.folium.data.db

import com.greenaltambe.folium.data.preferences.ReaderTheme
import com.greenaltambe.folium.data.preferences.ReaderThemes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

interface ReaderThemeRepository {
    /** Built-in themes followed by the user's own. */
    fun observeThemes(): Flow<List<ReaderTheme>>

    /** Saves a new theme (id = null) or an edited one, and returns its id. */
    suspend fun save(id: String?, name: String, backgroundColor: Int, textColor: Int): String
    suspend fun delete(id: String)
}

class DefaultReaderThemeRepository(private val dao: CustomReaderThemeDao) : ReaderThemeRepository {
    override fun observeThemes(): Flow<List<ReaderTheme>> = dao.observeAll().map { custom ->
        ReaderThemes.builtIn + custom.map {
            ReaderTheme(it.id, it.name, it.backgroundColor, it.textColor)
        }
    }

    override suspend fun save(id: String?, name: String, backgroundColor: Int, textColor: Int): String {
        val themeId = id ?: UUID.randomUUID().toString()
        // an edit keeps its original time, so the list does not reorder
        val createdAt = dao.getCreatedAt(themeId) ?: System.currentTimeMillis()
        dao.upsert(CustomReaderTheme(themeId, name, backgroundColor, textColor, createdAt))
        return themeId
    }

    override suspend fun delete(id: String) = dao.deleteById(id)
}
