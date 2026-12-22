package com.thangkieu.purrlight.core

/**
 * Kindle's "My Clippings.txt", ported from the bot (src/highlights/kindle.js): highlights grouped
 * by book, notes attached to the highlight they sit in, and only the latest version kept when a
 * highlight was extended on the Kindle.
 */
object Kindle {
    data class Item(var text: String, var note: String, val location: String, val start: Int?, val end: Int?)
    data class Book(val title: String, val author: String, val items: MutableList<Item> = mutableListOf())

    private val SPLIT = Regex("\\r?\\n==========\\r?\\n?")
    private val HEAD = Regex("^(.*\\S)\\s*\\(([^()]*)\\)\\s*$")
    private val LOC = Regex("(?:Location|Loc\\.|Position|Emplacement|posición)\\s+(\\d+)(?:-(\\d+))?", RegexOption.IGNORE_CASE)
    private val PAGE = Regex("page\\s+(\\d+)", RegexOption.IGNORE_CASE)
    private val BOOKMARK = Regex("bookmark|lesezeichen|marque-page|marcador", RegexOption.IGNORE_CASE)
    private val NOTE = Regex("note|notiz|remarque|nota", RegexOption.IGNORE_CASE)

    /** True when the text looks like a My Clippings.txt file. */
    fun looksLikeClippings(text: String) = text.contains("==========")

    fun parse(text: String): List<Book> {
        val books = LinkedHashMap<String, Book>()
        data class N(val book: Book, val text: String, val start: Int?)
        val notes = mutableListOf<N>()
        for (raw in text.removePrefix("\uFEFF").split(SPLIT)) {
            val lines = raw.replace("\uFEFF", "").split(Regex("\\r?\\n")).toMutableList()
            while (lines.isNotEmpty() && lines[0].isBlank()) lines.removeAt(0)
            if (lines.size < 2) continue
            val head = lines[0].trim()
            val meta = lines[1].trim()
            val body = lines.drop(2).joinToString(" ").replace(Regex("\\s+"), " ").trim()
            if (!meta.startsWith("-") || body.isEmpty()) continue
            if (BOOKMARK.containsMatchIn(meta)) continue

            val m = HEAD.find(head)
            val title = (if (m != null) m.groupValues[1] else head).trim().ifEmpty { "Kindle" }
            val author = m?.groupValues?.get(2)?.trim() ?: ""
            val loc = LOC.find(meta)
            val page = PAGE.find(meta)
            val start = loc?.groupValues?.get(1)?.toInt() ?: page?.groupValues?.get(1)?.toInt()
            val end = loc?.groupValues?.get(2)?.takeIf { it.isNotEmpty() }?.toInt() ?: start
            val location = when {
                loc != null -> "Location ${loc.groupValues[1]}"
                page != null -> "Page ${page.groupValues[1]}"
                else -> ""
            }
            val book = books.getOrPut(title) { Book(title, author) }
            if (NOTE.containsMatchIn(meta)) {
                notes += N(book, body, start)
                continue
            }
            val i = book.items.indexOfFirst { x ->
                (start != null && x.start == start) ||
                    (minOf(x.text.length, body.length) >= 20 && (x.text.contains(body) || body.contains(x.text)))
            }
            val item = Item(body, "", location, start, end)
            if (i >= 0) book.items[i] = item else book.items += item
        }
        for (n in notes) {
            val h = if (n.start == null) null else n.book.items.reversed().firstOrNull { x ->
                x.start != null && n.start >= x.start && n.start <= (x.end ?: x.start)
            }
            if (h != null) h.note = if (h.note.isNotEmpty()) "${h.note} ${n.text}" else n.text
            else n.book.items += Item(n.text, "", "", n.start, n.start)
        }
        return books.values.filter { it.items.isNotEmpty() }
    }
}
