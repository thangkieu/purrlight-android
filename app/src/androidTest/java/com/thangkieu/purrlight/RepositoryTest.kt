package com.thangkieu.purrlight

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.thangkieu.purrlight.core.BackupFormat
import com.thangkieu.purrlight.core.Grade
import com.thangkieu.purrlight.data.Repository
import com.thangkieu.purrlight.data.isRated
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Runs on the emulator against the real database: import, the daily set, rating, backup and restore. */
@RunWith(AndroidJUnit4::class)
class RepositoryTest {
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext
    private val repo = Repository.get(ctx)

    private val note = """
        # The Psychology of Money
        - Author: Morgan Housel

        ## Highlights
        - Controlling your time is the highest dividend money pays. (Location 1,001)
            - Note: The goal is to be free
        - Save. Just save.
        - Planning is important.
    """.trimIndent()

    // The bot's schedule for the first highlight, under its own id.
    private val reviews = """{"4hxs6c151h8sk":{"interval":8,"ease":2.65,"reps":2,"dueDay":20500,"lastSent":20490,"fav":true}}"""

    @Before fun clean() = runBlocking<Unit> {
        repo.dao.deleteAllBooks()
        repo.settingsStore.setSetDay(-1)
        repo.settingsStore.setCount(5)
    }

    @Test fun importKeepsTheBotsSchedule() = runBlocking<Unit> {
        val r = repo.importFiles(listOf("the-psychology-of-money.md" to note, "reviews.json" to reviews))
        assertEquals(3, r.highlightsAdded)
        assertEquals(1, r.schedulesKept)
        val h = repo.dao.allHighlights().first { it.text.startsWith("Controlling") }
        assertEquals(8, h.interval)
        assertEquals(2, h.reps)
        assertEquals(20500L, h.dueDay)
        assertTrue(h.fav)
        assertEquals("The goal is to be free", h.note)

        // Importing the same file again replaces the book but keeps each highlight's schedule.
        val again = repo.importFiles(listOf("the-psychology-of-money.md" to note))
        assertEquals(0, again.highlightsAdded)
        assertEquals(8, repo.dao.allHighlights().first { it.text.startsWith("Controlling") }.interval)
    }

    @Test fun dailySetAndRating() = runBlocking<Unit> {
        repo.importFiles(listOf("the-psychology-of-money.md" to note))
        val day = repo.ensureSet()
        val set = repo.dao.todaysSetNow()
        assertEquals(3, set.size)
        val first = set.first()
        val days = repo.rate(first.id, Grade.GOOD)
        assertEquals(3, days)
        val rated = repo.dao.highlight(first.id)!!
        assertTrue(isRated(rated, day))
        assertEquals(repo.today() + 3, rated.dueDay)
        for (h in set.drop(1)) repo.rate(h.id, Grade.EASY)
        assertTrue(day in repo.settingsStore.current().doneDays)
        repo.again()
        assertTrue(repo.dao.todaysSetNow().none { isRated(it, day) })
    }

    @Test fun lockedBackupRestores() = runBlocking<Unit> {
        repo.importFiles(listOf("the-psychology-of-money.md" to note))
        val data = repo.backupData()
        val text = BackupFormat.write(data, "purr purr")
        repo.dao.deleteAllBooks()
        assertEquals(0, repo.dao.count())
        repo.restore(BackupFormat.read(text, "purr purr"))
        assertEquals(3, repo.dao.count())
        assertNotNull(repo.dao.bookByKey("books/the-psychology-of-money.md"))
    }

    @Test fun samples() = runBlocking<Unit> {
        repo.addSamples()
        assertTrue(repo.dao.count() >= 5)
        assertTrue(repo.dao.todaysSetNow().isNotEmpty())
    }
}
