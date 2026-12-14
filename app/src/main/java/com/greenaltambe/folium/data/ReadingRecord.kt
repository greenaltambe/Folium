package com.greenaltambe.folium.data

import com.greenaltambe.folium.data.db.ReadingSession
import com.greenaltambe.folium.data.db.ReadingSessionDao
import com.greenaltambe.folium.data.db.SavedWord
import com.greenaltambe.folium.data.db.WordDao
import com.greenaltambe.folium.data.preferences.ReaderPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Writes down what is read and looked up, unless that is switched off. On a scope of its own,
 * as the last of it comes while the reader is being closed.
 */
class ReadingRecord(
    private val words: WordDao,
    private val sessions: ReadingSessionDao,
    private val preferences: ReaderPreferencesRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inTurn = Mutex() // so a meaning never gets in before its word

    fun lookedUp(word: SavedWord) {
        scope.launch {
            inTurn.withLock {
                if (!preferences.saveWordsFlow.first()) return@withLock
                // asked for again: the newest place, but the first date
                val before = words.get(word.word)
                words.upsert(if (before == null) word else word.copy(createdAt = before.createdAt))
            }
        }
    }

    fun read(session: ReadingSession) {
        scope.launch { if (preferences.recordReadingFlow.first()) sessions.add(session) }
    }
}
