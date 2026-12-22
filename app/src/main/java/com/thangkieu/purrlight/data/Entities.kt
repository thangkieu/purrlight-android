package com.thangkieu.purrlight.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.thangkieu.purrlight.core.Grade
import com.thangkieu.purrlight.core.ReviewState

@Entity(tableName = "books", indices = [Index(value = ["key"], unique = true)])
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** The bot's file key, like books/the-psychology-of-money.md. Keeps highlight ids the same as the bot's. */
    val key: String,
    val title: String,
    val author: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "highlights",
    foreignKeys = [ForeignKey(entity = BookEntity::class, parentColumns = ["id"], childColumns = ["bookId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("bookId")],
)
data class HighlightEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long,
    val text: String,
    val note: String = "",
    val location: String = "",
    val position: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val interval: Int = 0,
    val ease: Double = 2.5,
    val reps: Int = 0,
    /** Epoch day it's next due, or null if you haven't seen it yet. */
    val dueDay: Long? = null,
    val fav: Boolean = false,
    /** The day of the daily set it was last picked for. */
    val lastSent: Long? = null,
    /** Its place in today's set, or null when it isn't in it. */
    val setOrder: Int? = null,
    /** The day you last rated it, and how. */
    val ratedDay: Long? = null,
    val lastGrade: String? = null,
) {
    val review: ReviewState get() = ReviewState(interval, ease, reps, dueDay, fav)
    val grade: Grade? get() = Grade.of(lastGrade)

    fun withReview(s: ReviewState) = copy(interval = s.interval, ease = s.ease, reps = s.reps, dueDay = s.dueDay, fav = s.fav)
}

/** A book with its counts, for the library. */
data class BookRow(
    val id: Long,
    val key: String,
    val title: String,
    val author: String,
    @ColumnInfo(name = "count") val count: Int,
    @ColumnInfo(name = "notes") val notes: Int,
)
