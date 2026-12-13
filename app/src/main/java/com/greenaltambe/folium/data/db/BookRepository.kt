package com.greenaltambe.folium.data.db

import kotlinx.coroutines.flow.Flow

interface BookRepository {
    fun observeBooks(): Flow<List<Book>>
    suspend fun getBook(uri: String): Book?
    suspend fun syncDirectory(directoryUri: String, foundBooks: List<Book>)
    suspend fun booksIn(directoryUri: String): List<Book>
    suspend fun setHash(uri: String, contentHash: String)
    fun observeStates(): Flow<List<BookState>>
    suspend fun setStatus(contentHash: String, status: String?)

    /** What the file at [uri] says of its series. */
    suspend fun setFileSeries(uri: String, series: String, index: Double?)

    /** What the reader says of it, which wins. */
    suspend fun setSeries(contentHash: String, series: String, index: Double?)
}

/**
 * Repository implementation for the [Book] class.
 * @param bookDao the DAO for [Book] via Dependency Injection
 */
class DefaultBookRepository(
    private val bookDao: BookDao,
    private val states: BookStateDao,
) : BookRepository {
    override fun observeBooks(): Flow<List<Book>> = bookDao.getAll()
    override suspend fun getBook(uri: String): Book? = bookDao.getBookByUri(uri)
    override suspend fun syncDirectory(directoryUri: String, foundBooks: List<Book>) {
        val savedUris = bookDao.getUrisForDirectory(directoryUri) // books currently in db
        val foundUris = foundBooks.map { it.uri }.toSet() // books found in directory

        // save new books
        foundBooks.forEach { book ->
            bookDao.upsert(book)
            book.contentHash?.let { states.add(it, System.currentTimeMillis()) }
        }

        // bulk delete old books
        bookDao.deleteByUris(savedUris.filterNot { it in foundUris })
    }

    override suspend fun booksIn(directoryUri: String): List<Book> =
        bookDao.getForDirectory(directoryUri)

    override suspend fun setHash(uri: String, contentHash: String) {
        bookDao.setHash(uri, contentHash)
        states.add(contentHash, System.currentTimeMillis())
    }

    override fun observeStates(): Flow<List<BookState>> = states.observeAll()

    override suspend fun setStatus(contentHash: String, status: String?) {
        states.add(contentHash, System.currentTimeMillis())
        states.setStatus(contentHash, status)
    }

    override suspend fun setFileSeries(uri: String, series: String, index: Double?) =
        bookDao.setSeries(uri, series, index)

    override suspend fun setSeries(contentHash: String, series: String, index: Double?) {
        states.add(contentHash, System.currentTimeMillis())
        states.setSeries(contentHash, series, index)
    }
}