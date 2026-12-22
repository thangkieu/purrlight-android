package com.thangkieu.purrlight

import com.thangkieu.purrlight.core.Kindle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KindleTest {
    private val clippings = """
        Wuthering Heights (Emily Brontë)
        - Your Highlight on page 80 | Location 1220-1221 | Added on Monday, 1 December 2025 08:00:00

        Whatever our souls are made of, his and
        ==========
        Wuthering Heights (Emily Brontë)
        - Your Highlight on page 80 | Location 1220-1222 | Added on Monday, 1 December 2025 08:01:00

        Whatever our souls are made of, his and mine are the same.
        ==========
        Wuthering Heights (Emily Brontë)
        - Your Note on page 80 | Location 1221 | Added on Monday, 1 December 2025 08:02:00

        The famous line
        ==========
        Wuthering Heights (Emily Brontë)
        - Your Bookmark on page 90 | Location 1400 | Added on Monday, 1 December 2025 08:03:00


        ==========
    """.trimIndent()

    @Test fun keepsTheLongerVersionAndAttachesTheNote() {
        assertTrue(Kindle.looksLikeClippings(clippings))
        val books = Kindle.parse(clippings)
        assertEquals(1, books.size)
        val b = books[0]
        assertEquals("Wuthering Heights", b.title)
        assertEquals("Emily Brontë", b.author)
        assertEquals(1, b.items.size)
        assertEquals("Whatever our souls are made of, his and mine are the same.", b.items[0].text)
        assertEquals("The famous line", b.items[0].note)
        assertEquals("Location 1220", b.items[0].location)
    }
}
