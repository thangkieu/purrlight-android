package com.thangkieu.purrlight

import com.thangkieu.purrlight.core.BackupBook
import com.thangkieu.purrlight.core.BackupData
import com.thangkieu.purrlight.core.BackupFormat
import com.thangkieu.purrlight.core.BackupHighlight
import com.thangkieu.purrlight.core.BotReviews
import com.thangkieu.purrlight.core.ReviewState
import com.thangkieu.purrlight.core.SafetyCopies
import com.thangkieu.purrlight.core.WrongPassphrase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class BackupTest {
    private val data = BackupData(
        savedAt = 1_766_390_400_000,
        books = listOf(
            BackupBook(
                "books/wuthering-heights.md", "Wuthering Heights", "Emily Brontë", 1L,
                listOf(
                    BackupHighlight("Whatever our souls are made of", "the famous one", "Location 1220", 2L, ReviewState(8, 2.65, 2, 20_500, true), 20_490, "g"),
                    BackupHighlight("Proud people breed sad sorrows", "", "", 3L, ReviewState(), null, null),
                ),
            ),
        ),
        doneDays = listOf(20_498, 20_500),
    )

    @Test fun plainRoundTrip() {
        val text = BackupFormat.write(data, null)
        assertFalse(BackupFormat.isEncrypted(text))
        assertEquals(data, BackupFormat.read(text, null))
    }

    @Test fun lockedRoundTrip() {
        val text = BackupFormat.write(data, "purr purr")
        assertTrue(BackupFormat.isEncrypted(text))
        assertFalse(text.contains("Whatever our souls"))
        assertEquals(data, BackupFormat.read(text, "purr purr"))
    }

    @Test(expected = WrongPassphrase::class)
    fun wrongPassphrase() {
        BackupFormat.read(BackupFormat.write(data, "purr purr"), "meow meow")
    }

    /** Files in the format version 1.1.1 wrote, plain and locked, before the streak was in backups. */
    @Test fun backupsFromOlderVersionsStillOpen() {
        val plain = """{"app":"purrlight","version":1,"savedAt":5,"books":[{"key":"books/a.md","title":"A","author":"","createdAt":1,""" +
            """"highlights":[{"text":"One","note":"","location":"","createdAt":2,"interval":8,"ease":2.65,"reps":2,"dueDay":20500,"fav":true,"lastSent":null,"lastGrade":"g"}]}]}"""
        for (d in listOf(BackupFormat.read(plain, null), BackupFormat.read(LOCKED_1_1_1, "purr purr"))) {
            assertNull(d.doneDays)
            assertEquals(1, d.highlightCount)
            assertEquals(ReviewState(8, 2.65, 2, 20_500, true), d.books.single().highlights.single().review)
        }
    }

    @Test fun theLastFiveSafetyCopiesAreKept() {
        val folder = Files.createTempDirectory("purrlight").toFile()
        fun library(n: Int) = data.copy(savedAt = n.toLong())
        // The one copy an older Purrlight kept still counts, as the oldest.
        File(folder, "before-restore.json").writeText(BackupFormat.toJson(library(0)))
        val copies = SafetyCopies(folder)
        assertEquals(library(0), copies.newest()!!.second)
        for (n in 1..4) { copies.add(library(n), now = 100); copies.prune() }
        assertEquals(5, copies.all().size)
        copies.add(library(5), now = 100)
        copies.prune()
        assertEquals(5, copies.all().size)
        assertFalse(File(folder, "before-restore.json").exists())

        // Going back takes them newest first, and steps over one that can't be read.
        copies.all().last().writeText("{")
        for (n in 4 downTo 1) copies.newest()!!.let { (f, d) -> assertEquals(library(n), d); f.delete() }
        assertNull(copies.newest())
        folder.deleteRecursively()
    }

    @Test fun fileName() {
        assertTrue(BackupFormat.fileName(data.savedAt).matches(Regex("purrlight-backup-\\d{4}-\\d{2}-\\d{2}-\\d{6}\\.json")))
    }

    @Test fun botReviews() {
        val json = """{"4hxs6c151h8sk":{"id":"books/the-psychology-of-money.md#1gxbzbl","interval":8,"ease":2.65,"reps":2,"dueDay":20500,"lastSent":20490,"fav":true}}"""
        assertTrue(BotReviews.looksLikeReviews(json))
        val e = BotReviews.parse(json).getValue("4hxs6c151h8sk")
        assertEquals(ReviewState(8, 2.65, 2, 20500, true), e.state)
        assertEquals(20490L, e.lastSent)
        assertFalse(BotReviews.looksLikeReviews("""{"app":"purrlight"}"""))
    }

    private companion object {
        const val LOCKED_1_1_1 = """{"app":"purrlight","version":1,"encrypted":true,"savedAt":5,"kdf":"PBKDF2WithHmacSHA256","iterations":120000,"salt":"Pf5H9S1OlSk4HJgUAoLrUA==","iv":"zGGsKP12EdWDNR6r","data":"A1X9lJJUI8UJfBK+GrebsVCiqJdd7DNGXN3ALpu1vUskCj+3ZeNatUUXDcQuG8nKyP6Apl3TRwsQd/pYF3h8QubYZQGZzvPi034XLzFo3sE1Nk4GCXr18eOyTos62mijhN8gHYhkVKQRFksyvKf6GOuppdTdGJf9ea9rcMLelmasJeSx0zU+upyEL41hQ4bci3hS8n5571jmJc/mp2KMOs1hucdwrDqSuU1h+f68ckRFEHDZtiS57xw82ksIW5jserb4k4+3yBV+G1i5ZQqakrpZ9mCSlsjcnmNUjODn/yovCpk1fPnwggY/aPdbty4FjVf021n0ocdtFAuROQxjq4KD/3hH+3430VJKZaJOF2/EncdIe0EcXZOmb+lhzJCP"}"""
    }
}
