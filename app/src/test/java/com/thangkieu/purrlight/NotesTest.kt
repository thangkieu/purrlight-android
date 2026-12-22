package com.thangkieu.purrlight

import com.thangkieu.purrlight.core.Notes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotesTest {
    /** Values worked out with the bot's own hash function, so imported schedules line up. */
    @Test fun hashMatchesTheBot() {
        assertEquals("4bj995", Notes.hash("hello"))
        assertEquals("1gxbzbl", Notes.hash("Controlling your time is the highest dividend money pays."))
        assertEquals("92jh11", Notes.hash("Cái ly là để sử dụng"))
        assertEquals("4hxs6c151h8sk", Notes.shortId("books/the-psychology-of-money.md#1gxbzbl"))
    }

    @Test fun keysAndSlugs() {
        assertEquals("books/the-psychology-of-money.md", Notes.keyFor("The Psychology of Money"))
        assertEquals("books/the-psychology-of-money.md", Notes.keyFor("the-psychology-of-money.md"))
        assertEquals("books/một-cội-cây-rừng.md", Notes.keyFor("Một Cội Cây Rừng"))
        assertEquals("inbox", Notes.slug("!!!"))
    }

    @Test fun readsANote() {
        val md = """
            # The Psychology of Money
            - Author: [[Morgan Housel]]

            ## Highlights
            - Controlling your time is the highest dividend money pays. (Location 1,001)
                - Note: The goal is to be free
            - Save. Just save.
        """.trimIndent()
        val n = Notes.parseNote(md, Notes.keyFor("the-psychology-of-money.md"))
        assertEquals("The Psychology of Money", n.title)
        assertEquals("Morgan Housel", n.author)
        assertEquals(2, n.highlights.size)
        val h = n.highlights[0]
        assertEquals("Controlling your time is the highest dividend money pays.", h.text)
        assertEquals("Location 1,001", h.location)
        assertEquals("The goal is to be free", h.note)
        assertEquals("books/the-psychology-of-money.md#1gxbzbl", h.botId)
        assertEquals("", n.highlights[1].note)
    }

    @Test fun writesAndReadsBack() {
        val md = Notes.toMarkdown("Book", "Someone", listOf(Triple("A line", "a note", "Page 3"), Triple("Another", "", "")))
        val n = Notes.parseNote(md, "books/book.md")
        assertEquals(listOf("A line", "Another"), n.highlights.map { it.text })
        assertEquals("a note", n.highlights[0].note)
        assertEquals("Page 3", n.highlights[0].location)
        assertEquals("Someone", n.author)
    }

    @Test fun sharedText() {
        val i = Notes.parseIncoming("Wuthering Heights | Emily Brontë\nWhatever our souls are made of,\nhis and mine are the same.\nNote: the famous one")
        assertEquals("Wuthering Heights", i.title)
        assertEquals("Emily Brontë", i.author)
        assertEquals("Whatever our souls are made of, his and mine are the same.", i.quote)
        assertEquals("the famous one", i.note)
        assertEquals(Notes.INBOX, Notes.parseIncoming("Just a line").title)
    }

    @Test fun searchIgnoresAccentsAndNeedsEveryWord() {
        assertTrue(Notes.matches("ca ly", "Cái ly là để sử dụng"))
        assertTrue(Notes.matches("dung ly", "Cái ly là để sử dụng"))
        assertFalse(Notes.matches("ca phe", "Cái ly là để sử dụng"))
        assertTrue(Notes.matches("housel save", "Save. Just save.", "", "The Psychology of Money", "Morgan Housel"))
        assertTrue(Notes.matches("  ", "anything"))
    }
}
