package com.greenaltambe.folium.data.db

import com.greenaltambe.folium.data.parser.FileDetails
import kotlinx.coroutines.flow.Flow

interface BookRepository {
    fun observeBooks(): Flow<List<Book>>
    suspend fun getBook(uri: String): Book?
    suspend fun syncDirectory(directoryUri: String, foundBooks: List<Book>)
    suspend fun booksIn(directoryUri: String): List<Book>
    suspend fun setHash(uri: String, contentHash: String)
    fun observeStates(): Flow<List<BookState>>
    suspend fun setStatus(contentHash: String, status: String?)

    suspend fun state(contentHash: String): BookState?

    /** A title and author given by hand; null goes back to the file's. */
    suspend fun setNames(contentHash: String, title: String?, author: String?)

    /** The author alone, the title left as it is; null goes back to the file's. */
    suspend fun setAuthor(contentHash: String, author: String?)

    /** Takes a book out of the library, or puts it back. The file is not touched. */
    suspend fun setHidden(contentHash: String, hidden: Boolean)

    /** What the file at [uri] says of itself. */
    suspend fun setFileDetails(uri: String, details: FileDetails)

    /** What the reader says of it, which wins. */
    suspend fun setSeries(contentHash: String, series: String, index: Double?)

    /** Goes back to the series the file itself gives. */
    suspend fun resetSeries(contentHash: String)

    /** Puts these back exactly as they are, to undo a change. */
    suspend fun restore(states: List<BookState>)

    fun observeCollections(): Flow<List<BookCollection>>
    fun observeMembers(): Flow<List<CollectionBook>>

    /** Makes a collection of [hashes] under [name]. */
    suspend fun createCollection(name: String, hashes: List<String>)
    suspend fun renameCollection(id: Long, name: String)

    /** Forgets the collection; its books stay in the library. */
    suspend fun deleteCollection(id: Long)
    suspend fun setCollected(id: Long, hashes: List<String>, inIt: Boolean)
}

/**
 * Repository implementation for the [Book] class.
 * @param bookDao the DAO for [Book] via Dependency Injection
 */
class DefaultBookRepository(
    private val bookDao: BookDao,
    private val states: BookStateDao,
    private val collections: CollectionDao,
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

    override suspend fun state(contentHash: String): BookState? = states.get(contentHash)

    override suspend fun setNames(contentHash: String, title: String?, author: String?) {
        states.add(contentHash, System.currentTimeMillis())
        states.setNames(contentHash, title, author)
    }

    override suspend fun setAuthor(contentHash: String, author: String?) {
        states.add(contentHash, System.currentTimeMillis())
        states.setAuthor(contentHash, author)
    }

    override suspend fun setHidden(contentHash: String, hidden: Boolean) {
        states.add(contentHash, System.currentTimeMillis())
        states.setHidden(contentHash, hidden)
    }

    override suspend fun setFileDetails(uri: String, details: FileDetails) = bookDao.setDetails(
        uri,
        details.series?.name.orEmpty(),
        details.series?.index,
        details.genres.joinToString("\n"),
        details.language.orEmpty(),
        details.publisher.orEmpty(),
        details.year,
        details.authors.joinToString(", ").ifEmpty { null },
    )

    override suspend fun setSeries(contentHash: String, series: String, index: Double?) {
        states.add(contentHash, System.currentTimeMillis())
        states.setSeries(contentHash, series, index)
    }

    override suspend fun resetSeries(contentHash: String) = states.resetSeries(contentHash)

    override suspend fun restore(states: List<BookState>) = this.states.update(states)

    override fun observeCollections(): Flow<List<BookCollection>> = collections.observeAll()
    override fun observeMembers(): Flow<List<CollectionBook>> = collections.observeMembers()

    override suspend fun createCollection(name: String, hashes: List<String>) {
        val id = collections.insert(BookCollection(name = name))
        setCollected(id, hashes, true)
    }

    override suspend fun renameCollection(id: Long, name: String) = collections.rename(id, name)

    override suspend fun deleteCollection(id: Long) {
        collections.empty(id)
        collections.delete(id)
    }

    override suspend fun setCollected(id: Long, hashes: List<String>, inIt: Boolean) {
        if (inIt) collections.add(hashes.map { CollectionBook(id, it) })
        else collections.remove(id, hashes)
    }
}