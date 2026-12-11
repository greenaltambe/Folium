package com.greenaltambe.folium.data.db

interface ReadingProgressRepository {
    suspend fun getProgress(bookHash: String): ReadingProgress?
    suspend fun saveProgress(bookHash: String, chapterIndex: Int, chapterProgress: Double)
}

/**
 * Repository implementation for [ReadingProgress].
 * @param dao the DAO for [ReadingProgress] via Dependency Injection
 */
class DefaultReadingProgressRepository(
    private val dao: ReadingProgressDao
) : ReadingProgressRepository {
    override suspend fun getProgress(bookHash: String): ReadingProgress? = dao.get(bookHash)

    override suspend fun saveProgress(bookHash: String, chapterIndex: Int, chapterProgress: Double) {
        dao.upsert(
            ReadingProgress(
                bookHash = bookHash,
                chapterIndex = chapterIndex,
                chapterProgress = chapterProgress.coerceIn(0.0, 1.0),
                updatedAt = System.currentTimeMillis(),
            )
        )
    }
}
