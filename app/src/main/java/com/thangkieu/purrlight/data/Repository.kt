package com.thangkieu.purrlight.data

import android.content.Context
import com.thangkieu.purrlight.core.BackupBook
import com.thangkieu.purrlight.core.BackupData
import com.thangkieu.purrlight.core.BackupHighlight
import com.thangkieu.purrlight.core.BotReviews
import com.thangkieu.purrlight.core.Grade
import com.thangkieu.purrlight.core.Kindle
import com.thangkieu.purrlight.core.Notes
import com.thangkieu.purrlight.core.Schedule
import com.thangkieu.purrlight.widgets.Widgets
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.LocalDateTime

/** What an import did, for the message after it. */
data class ImportResult(
    val booksAdded: Int = 0,
    val booksReplaced: Int = 0,
    val highlightsAdded: Int = 0,
    val skipped: Int = 0,
    val schedulesKept: Int = 0,
    val unreadable: List<String> = emptyList(),
) {
    operator fun plus(o: ImportResult) = ImportResult(
        booksAdded + o.booksAdded, booksReplaced + o.booksReplaced, highlightsAdded + o.highlightsAdded,
        skipped + o.skipped, schedulesKept + o.schedulesKept, unreadable + o.unreadable,
    )

    fun summary(): String {
        val parts = mutableListOf<String>()
        if (highlightsAdded > 0) parts += "$highlightsAdded ${plural(highlightsAdded, "highlight")} added"
        val books = booksAdded + booksReplaced
        if (books > 0) parts += "$books ${plural(books, "book")}" + (if (booksReplaced > 0) " ($booksReplaced replaced)" else "")
        if (schedulesKept > 0) parts += "review schedule kept for $schedulesKept"
        if (skipped > 0) parts += "$skipped already saved, so skipped"
        var s = if (parts.isEmpty()) "Nothing new to add." else parts.joinToString(", ").replaceFirstChar { it.uppercase() } + "."
        if (unreadable.isNotEmpty()) s += " Couldn't read: " + unreadable.joinToString(", ") + "."
        return s
    }
}

fun plural(n: Int, word: String) = if (n == 1) word else word + "s"

/** Rated for the set made on [setDay]. Rating happens on or after the set's day. */
fun isRated(h: HighlightEntity, setDay: Long): Boolean = (h.ratedDay ?: Long.MIN_VALUE) >= setDay

class Repository private constructor(private val context: Context) {
    val dao = PurrlightDatabase.get(context).dao()
    val settingsStore = SettingsStore(context)
    private val setLock = Mutex()

    companion object {
        @Volatile private var instance: Repository? = null
        fun get(context: Context): Repository = instance ?: synchronized(this) {
            instance ?: Repository(context.applicationContext).also { instance = it }
        }
    }

    fun today(): Long = LocalDate.now().toEpochDay()

    /** Before the set hour you're still on yesterday's set. */
    fun currentSetDay(hour: Int, now: LocalDateTime = LocalDateTime.now()): Long =
        now.toLocalDate().toEpochDay() - (if (now.hour < hour) 1 else 0)

    /** Makes today's set if it hasn't been made yet. Returns the day it's for. */
    suspend fun ensureSet(): Long = setLock.withLock {
        val s = settingsStore.current()
        val day = currentSetDay(s.hour)
        val set = dao.todaysSetNow()
        if (s.setDay >= day && (set.isNotEmpty() || dao.count() == 0)) return@withLock s.setDay
        val all = dao.allHighlights()
        val picks = Schedule.pick(all, { it.review }, day, s.count)
        dao.clearSet()
        dao.updateHighlights(
            picks.mapIndexed { i, h ->
                h.withReview(Schedule.untapped(h.review, day)).copy(setOrder = i, lastSent = day)
            },
        )
        settingsStore.setSetDay(day)
        Widgets.refresh(context)
        day
    }

    /** Rates a highlight and returns how many days until it comes back. Finishing the set counts toward the streak. */
    suspend fun rate(id: Long, grade: Grade): Int {
        val h = dao.highlight(id) ?: return 0
        val next = Schedule.rate(h.review, grade, today())
        dao.updateHighlight(h.withReview(next).copy(ratedDay = today(), lastGrade = grade.code))
        val setDay = settingsStore.current().setDay
        val set = dao.todaysSetNow()
        if (set.isNotEmpty() && set.all { isRated(it, setDay) }) settingsStore.addDoneDay(setDay)
        Widgets.refresh(context)
        return next.interval
    }

    /** Lets you go through today's set again. */
    suspend fun again() {
        dao.clearRated()
        Widgets.refresh(context)
    }

    suspend fun startEmpty() = settingsStore.setStarted()

    /** A few public domain highlights to try the app with. */
    suspend fun addSamples() {
        val wh = bookFor("Wuthering Heights", "Emily Brontë")
        val pp = bookFor("Pride and Prejudice", "Jane Austen")
        suspend fun add(bookId: Long, text: String, note: String = "") {
            dao.insertHighlight(HighlightEntity(bookId = bookId, text = text, note = note, position = dao.lastPosition(bookId) + 1))
        }
        add(wh.id, "Whatever our souls are made of, his and mine are the same.", "The line everyone remembers.")
        add(wh.id, "I have dreamt in my life, dreams that have stayed with me ever after, and changed my ideas: they have gone through and through me, like wine through water, and altered the colour of my mind.")
        add(wh.id, "Proud people breed sad sorrows for themselves.")
        add(pp.id, "It is a truth universally acknowledged, that a single man in possession of a good fortune, must be in want of a wife.", "The famous first line.")
        add(pp.id, "I declare after all there is no enjoyment like reading!")
        settingsStore.setStarted()
        settingsStore.setSetDay(-1)
        ensureSet()
    }

    suspend fun setFav(id: Long, fav: Boolean) {
        val h = dao.highlight(id) ?: return
        dao.updateHighlight(h.withReview(Schedule.setFav(h.review, fav, today())))
        Widgets.refresh(context)
    }

    private suspend fun bookFor(title: String, author: String): BookEntity {
        val key = Notes.keyFor(title)
        dao.bookByKey(key)?.let { b ->
            if (b.author.isBlank() && author.isNotBlank()) dao.updateBook(b.copy(author = author))
            return dao.book(b.id)!!
        }
        val id = dao.insertBook(BookEntity(key = key, title = title.trim(), author = author.trim()))
        return dao.book(id)!!
    }

    suspend fun addHighlight(bookId: Long?, newTitle: String, newAuthor: String, text: String, note: String): Long {
        val book = bookId?.let { dao.book(it) } ?: bookFor(newTitle.ifBlank { Notes.INBOX }, newAuthor)
        val id = dao.insertHighlight(
            HighlightEntity(
                bookId = book.id,
                text = text.replace(Regex("\\s+"), " ").trim(),
                note = note.replace(Regex("\\s+"), " ").trim(),
                position = dao.lastPosition(book.id) + 1,
            ),
        )
        Widgets.refresh(context)
        return id
    }

    /** Editing keeps the highlight's review schedule. */
    suspend fun updateHighlight(id: Long, text: String, note: String) {
        val h = dao.highlight(id) ?: return
        dao.updateHighlight(h.copy(text = text.replace(Regex("\\s+"), " ").trim(), note = note.replace(Regex("\\s+"), " ").trim()))
        Widgets.refresh(context)
    }

    suspend fun deleteHighlight(id: Long) {
        dao.highlight(id)?.let { dao.deleteHighlight(it) }
        Widgets.refresh(context)
    }

    suspend fun deleteBook(id: Long) {
        dao.deleteBook(id)
        Widgets.refresh(context)
    }

    /**
     * Imports files: .md notes (a file with the same name replaces that book, as in the bot),
     * Kindle's My Clippings.txt, and the bot's reviews.json, which brings over each highlight's schedule.
     */
    suspend fun importFiles(files: List<Pair<String, String>>): ImportResult {
        var result = ImportResult()
        val reviews = mutableListOf<String>()
        for ((name, text) in files) {
            val lower = name.lowercase()
            result += when {
                lower.endsWith(".md") || lower.endsWith(".markdown") -> importMarkdown(name, text)
                Kindle.looksLikeClippings(text) -> importKindle(text)
                lower.endsWith(".json") && BotReviews.looksLikeReviews(text) -> { reviews += text; ImportResult() }
                else -> ImportResult(unreadable = listOf(name))
            }
        }
        for (r in reviews) result += importReviews(r)
        if (result.highlightsAdded > 0 || result.schedulesKept > 0) settingsStore.setStarted()
        Widgets.refresh(context)
        return result
    }

    suspend fun importMarkdown(name: String, text: String): ImportResult {
        val key = Notes.keyFor(name)
        val parsed = Notes.parseNote(text, key)
        if (parsed.highlights.isEmpty()) return ImportResult(unreadable = listOf(name))
        val existing = dao.bookByKey(key)
        val old = existing?.let { b -> dao.highlightsOf(b.id).associateBy { Notes.norm(it.text) } } ?: emptyMap()
        val bookId = if (existing != null) {
            dao.updateBook(existing.copy(title = parsed.title, author = parsed.author))
            dao.deleteHighlightsOf(existing.id)
            existing.id
        } else {
            dao.insertBook(BookEntity(key = key, title = parsed.title, author = parsed.author))
        }
        dao.insertHighlights(
            parsed.highlights.mapIndexed { i, p ->
                val prev = old[Notes.norm(p.text)]
                (prev?.copy(id = 0, bookId = bookId, note = p.note, location = p.location, position = i, setOrder = null)
                    ?: HighlightEntity(bookId = bookId, text = p.text, note = p.note, location = p.location, position = i))
            },
        )
        return ImportResult(
            booksAdded = if (existing == null) 1 else 0,
            booksReplaced = if (existing != null) 1 else 0,
            highlightsAdded = parsed.highlights.count { old[Notes.norm(it.text)] == null },
        )
    }

    suspend fun importKindle(text: String): ImportResult {
        val books = Kindle.parse(text)
        if (books.isEmpty()) return ImportResult(unreadable = listOf("My Clippings.txt"))
        var added = 0
        var skipped = 0
        var newBooks = 0
        for (b in books) {
            val before = dao.bookByKey(Notes.keyFor(b.title))
            val book = bookFor(b.title, b.author)
            if (before == null) newBooks++
            val have = dao.highlightsOf(book.id).map { Notes.norm(it.text) }.toMutableSet()
            var pos = dao.lastPosition(book.id) + 1
            val out = mutableListOf<HighlightEntity>()
            for (h in b.items) {
                if (!have.add(Notes.norm(h.text))) { skipped++; continue }
                out += HighlightEntity(bookId = book.id, text = h.text, note = h.note, location = h.location, position = pos++)
            }
            dao.insertHighlights(out)
            added += out.size
        }
        return ImportResult(booksAdded = newBooks, highlightsAdded = added, skipped = skipped)
    }

    /** Matches the bot's schedule to highlights by the bot's own ids. */
    suspend fun importReviews(text: String): ImportResult {
        val entries = runCatching { BotReviews.parse(text) }.getOrNull() ?: return ImportResult(unreadable = listOf("reviews.json"))
        val books = dao.allBooks().associateBy { it.id }
        val changed = mutableListOf<HighlightEntity>()
        for (h in dao.allHighlights()) {
            val key = books[h.bookId]?.key ?: continue
            val e = entries[Notes.shortId("$key#${Notes.hash(h.text)}")] ?: continue
            changed += h.withReview(e.state).copy(lastSent = e.lastSent)
        }
        dao.updateHighlights(changed)
        return ImportResult(schedulesKept = changed.size)
    }

    /** Nothing here to back up. Purrlight never backs this up by itself, so it can't push out your real backups. */
    suspend fun isEmpty(): Boolean = dao.count() == 0

    suspend fun backupData(): BackupData {
        val hs = dao.allHighlights().groupBy { it.bookId }
        return BackupData(
            savedAt = System.currentTimeMillis(),
            books = dao.allBooks().map { b ->
                BackupBook(
                    key = b.key, title = b.title, author = b.author, createdAt = b.createdAt,
                    highlights = (hs[b.id] ?: emptyList()).sortedBy { it.position }.map { h ->
                        BackupHighlight(h.text, h.note, h.location, h.createdAt, h.review, h.lastSent, h.lastGrade)
                    },
                )
            },
            doneDays = settingsStore.current().doneDays,
        )
    }

    /** Replaces everything on this phone with a backup. An older backup without the streak leaves yours as it is. */
    suspend fun restore(data: BackupData) {
        dao.replaceAll(
            data.books.map { b ->
                BookEntity(key = b.key, title = b.title, author = b.author, createdAt = b.createdAt) to
                    b.highlights.mapIndexed { i, h ->
                        HighlightEntity(
                            bookId = 0, text = h.text, note = h.note, location = h.location, position = i, createdAt = h.createdAt,
                            lastSent = h.lastSent, lastGrade = h.lastGrade,
                        ).withReview(h.review)
                    }
            },
        )
        data.doneDays?.let { settingsStore.setDoneDays(it) }
        settingsStore.setSetDay(-1)
        settingsStore.setStarted()
        ensureSet()
        Widgets.refresh(context)
    }

    /** Every book as a markdown file in the bot's format: (file name, text). */
    suspend fun exportMarkdown(): List<Pair<String, String>> {
        val hs = dao.allHighlights().groupBy { it.bookId }
        return dao.allBooks().map { b ->
            b.key.substringAfterLast('/') to Notes.toMarkdown(
                b.title, b.author,
                (hs[b.id] ?: emptyList()).sortedBy { it.position }.map { Triple(it.text, it.note, it.location) },
            )
        }
    }
}
