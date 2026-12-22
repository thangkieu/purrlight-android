package com.thangkieu.purrlight

import com.thangkieu.purrlight.core.BackupBook
import com.thangkieu.purrlight.core.BackupData
import com.thangkieu.purrlight.core.BackupFormat
import com.thangkieu.purrlight.core.BackupHighlight
import com.thangkieu.purrlight.core.BotReviews
import com.thangkieu.purrlight.core.ReviewState
import com.thangkieu.purrlight.core.WrongPassphrase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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
}
