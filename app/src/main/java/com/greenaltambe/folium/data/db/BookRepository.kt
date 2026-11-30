package com.greenaltambe.folium.data.db

import kotlinx.coroutines.flow.Flow

interface BookRepository {
    fun observeBooks(): Flow<List<Book>>
    suspend fun getBook(uri: String): Book?
    suspend fun syncDirectory(directoryUri: String, foundBooks: List<Book>)
}

/**
 * Repository implementation for the [Book] class.
 * @param bookDao the DAO for [Book] via Dependency Injection
 */
class DefaultBookRepository(private val bookDao: BookDao) : BookRepository {
    override fun observeBooks(): Flow<List<Book>> = bookDao.getAll()
    override suspend fun getBook(uri: String): Book? = bookDao.getBookByUri(uri)
    override suspend fun syncDirectory(directoryUri: String, foundBooks: List<Book>) {
        val savedUris = bookDao.getUrisForDirectory(directoryUri) // books currently in db
        val foundUris = foundBooks.map { it.uri }.toSet() // books found in directory

        // save new books
        foundBooks.forEach {
            bookDao.upsert(it)
        }

        // bulk delete old books
        bookDao.deleteByUris(savedUris.filterNot { it in foundUris })
    }
}