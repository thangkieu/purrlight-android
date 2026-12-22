package com.thangkieu.purrlight.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PurrlightDao {
    @Query(
        "SELECT b.id, b.`key`, b.title, b.author, COUNT(h.id) AS count, " +
            "COALESCE(SUM(CASE WHEN h.note != '' THEN 1 ELSE 0 END), 0) AS notes " +
            "FROM books b LEFT JOIN highlights h ON h.bookId = b.id GROUP BY b.id ORDER BY b.title COLLATE NOCASE",
    )
    fun bookRows(): Flow<List<BookRow>>

    @Query("SELECT * FROM books ORDER BY title COLLATE NOCASE")
    fun books(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books")
    suspend fun allBooks(): List<BookEntity>

    @Query("SELECT * FROM books WHERE id = :id")
    suspend fun book(id: Long): BookEntity?

    @Query("SELECT * FROM books WHERE id = :id")
    fun bookFlow(id: Long): Flow<BookEntity?>

    @Query("SELECT * FROM books WHERE `key` = :key")
    suspend fun bookByKey(key: String): BookEntity?

    @Insert
    suspend fun insertBook(b: BookEntity): Long

    @Update
    suspend fun updateBook(b: BookEntity)

    @Query("DELETE FROM books WHERE id = :id")
    suspend fun deleteBook(id: Long)

    @Query("SELECT * FROM highlights ORDER BY bookId, position")
    fun highlights(): Flow<List<HighlightEntity>>

    @Query("SELECT * FROM highlights")
    suspend fun allHighlights(): List<HighlightEntity>

    @Query("SELECT * FROM highlights WHERE bookId = :bookId ORDER BY position, id")
    fun bookHighlights(bookId: Long): Flow<List<HighlightEntity>>

    @Query("SELECT * FROM highlights WHERE bookId = :bookId ORDER BY position, id")
    suspend fun highlightsOf(bookId: Long): List<HighlightEntity>

    @Query("SELECT * FROM highlights WHERE id = :id")
    suspend fun highlight(id: Long): HighlightEntity?

    @Query("SELECT * FROM highlights WHERE id = :id")
    fun highlightFlow(id: Long): Flow<HighlightEntity?>

    @Query("SELECT * FROM highlights WHERE setOrder IS NOT NULL ORDER BY setOrder")
    fun todaysSet(): Flow<List<HighlightEntity>>

    @Query("SELECT * FROM highlights WHERE setOrder IS NOT NULL ORDER BY setOrder")
    suspend fun todaysSetNow(): List<HighlightEntity>

    @Query("SELECT COALESCE(MAX(position), -1) FROM highlights WHERE bookId = :bookId")
    suspend fun lastPosition(bookId: Long): Int

    @Query("SELECT COUNT(*) FROM highlights")
    suspend fun count(): Int

    @Insert
    suspend fun insertHighlight(h: HighlightEntity): Long

    @Insert
    suspend fun insertHighlights(h: List<HighlightEntity>)

    @Update
    suspend fun updateHighlight(h: HighlightEntity)

    @Update
    suspend fun updateHighlights(h: List<HighlightEntity>)

    @Delete
    suspend fun deleteHighlight(h: HighlightEntity)

    @Query("DELETE FROM highlights WHERE bookId = :bookId")
    suspend fun deleteHighlightsOf(bookId: Long)

    @Query("UPDATE highlights SET setOrder = NULL WHERE setOrder IS NOT NULL")
    suspend fun clearSet()

    @Query("UPDATE highlights SET ratedDay = NULL WHERE setOrder IS NOT NULL")
    suspend fun clearRated()

    @Query("DELETE FROM books")
    suspend fun deleteAllBooks()

    @Transaction
    suspend fun replaceAll(books: List<Pair<BookEntity, List<HighlightEntity>>>) {
        deleteAllBooks()
        for ((b, hs) in books) {
            val id = insertBook(b.copy(id = 0))
            insertHighlights(hs.map { it.copy(id = 0, bookId = id) })
        }
    }
}
