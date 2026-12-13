package com.greenaltambe.folium.data.db

import kotlinx.coroutines.flow.Flow

interface ReadingProgressRepository {
    fun observeAll(): Flow<List<ReadingProgress>>
    suspend fun getProgress(bookHash: String): ReadingProgress?

    /** Forgets the place, so the book starts over. */
    suspend fun clear(bookHash: String)

    /** A null [fraction] means it is not known just now: the last one known is kept. */
    suspend fun saveProgress(
        bookHash: String,
        chapterIndex: Int,
        chapterProgress: Double,
        fraction: Double?,
    )
}

/**
 * Repository implementation for [ReadingProgress].
 * @param dao the DAO for [ReadingProgress] via Dependency Injection
 */
class DefaultReadingProgressRepository(
    private val dao: ReadingProgressDao,
    private val states: BookStateDao,
) : ReadingProgressRepository {
    override fun observeAll(): Flow<List<ReadingProgress>> = dao.observeAll()

    override suspend fun getProgress(bookHash: String): ReadingProgress? = dao.get(bookHash)

    override suspend fun clear(bookHash: String) = dao.delete(bookHash)

    override suspend fun saveProgress(
        bookHash: String,
        chapterIndex: Int,
        chapterProgress: Double,
        fraction: Double?,
    ) {
        dao.upsert(
            ReadingProgress(
                bookHash = bookHash,
                chapterIndex = chapterIndex,
                chapterProgress = chapterProgress.coerceIn(0.0, 1.0),
                updatedAt = System.currentTimeMillis(),
                fraction = fraction?.coerceIn(0.0, 1.0) ?: dao.get(bookHash)?.fraction,
            )
        )
        states.read(bookHash)
    }
}
