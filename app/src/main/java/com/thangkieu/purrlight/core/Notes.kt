package com.thangkieu.purrlight.core

import java.text.Normalizer
import java.util.Locale

/**
 * Reading and writing highlight notes, ported from the Telegram bot (src/highlights/notes.js)
 * so that the same files read the same way and highlights get the same ids.
 *
 * Note format (Readwise's markdown export works as is):
 *   # Book title
 *   - Author: Name
 *   ## Highlights
 *   - Highlight text (Location 20)
 *       - Note: my note
 */
data class ParsedHighlight(
    val text: String,
    val note: String,
    val location: String,
    /** The bot's id for this highlight: "<file key>#<hash of text>". */
    val botId: String,
) {
    /** The bot's short id, used as the key in its _state/reviews.json. */
    val shortId: String get() = Notes.shortId(botId)
}

data class ParsedNote(val title: String, val author: String, val highlights: List<ParsedHighlight>)

data class Incoming(val title: String, val author: String, val quote: String, val note: String)

object Notes {
    const val BOOKS = "books/"
    const val INBOX = "Inbox"

    private val H1 = Regex("^#\\s+(.+)")
    private val HN = Regex("^#{2,6}\\s+(.+)")
    private val META = Regex("^-\\s+Author:\\s*(.+)$", RegexOption.IGNORE_CASE)
    private val NOTE = Regex("^\\s+[-*]\\s+\\*{0,2}Note:?\\*{0,2}:?\\s*(.+)$", RegexOption.IGNORE_CASE)
    private val ITEM = Regex("^[-*]\\s+(.+)$")
    private val LOC = Regex("\\s*\\(\\[?(Location|Page)\\s+([\\d,]+)\\]?(\\([^)]*\\))?\\)\\s*$", RegexOption.IGNORE_CASE)
    private val YAML = Regex("^(title|author)\\s*:\\s*(.+)$", RegexOption.IGNORE_CASE)
    private val NOTE_LINE = Regex("^note:\\s*(.+)$", RegexOption.IGNORE_CASE)

    /** The bot's key for a book file name or title: books/<slug>.md */
    fun keyFor(name: String): String = BOOKS + slug(name.replace(Regex("\\.md$", RegexOption.IGNORE_CASE), "")) + ".md"

    fun parseNote(text: String, key: String): ParsedNote {
        val lines = text.replace("\r\n", "\n").split("\n")
        var title = key.substringAfterLast('/').replace(Regex("\\.md$", RegexOption.IGNORE_CASE), "")
        var author = ""
        var i = 0

        if (lines.isNotEmpty() && lines[0].trim() == "---") {
            i = 1
            while (i < lines.size && lines[i].trim() != "---") {
                YAML.find(lines[i])?.let { m ->
                    val v = m.groupValues[2].trim().replace(Regex("^[\"']|[\"']$"), "")
                    if (m.groupValues[1].lowercase(Locale.ROOT) == "title") title = v else author = v
                }
                i++
            }
            i++
        }

        val out = mutableListOf<MutableHighlight>()
        var section = ""
        var current: MutableHighlight? = null
        while (i < lines.size) {
            val line = lines[i]
            i++
            val h1 = H1.find(line)
            if (h1 != null) {
                title = h1.groupValues[1].trim()
                continue
            }
            val hN = HN.find(line)
            if (hN != null) {
                section = hN.groupValues[1].trim().lowercase(Locale.ROOT)
                current = null
                continue
            }
            val meta = META.find(line)
            if (meta != null) {
                if (author.isEmpty()) author = meta.groupValues[1].trim().removePrefix("[[").removeSuffix("]]")
                continue
            }
            if (section == "metadata") continue

            val note = NOTE.find(line)
            if (note != null && current != null) {
                current.note = note.groupValues[1].trim()
                continue
            }
            val item = ITEM.find(line) ?: continue
            var body = item.groupValues[1].trim()
            var location = ""
            val loc = LOC.find(body)
            if (loc != null) {
                location = "${loc.groupValues[1]} ${loc.groupValues[2]}"
                body = body.substring(0, loc.range.first).trim()
            }
            if (body.isEmpty()) continue
            current = MutableHighlight(body, "", location)
            out += current
        }
        return ParsedNote(title, author, out.map { ParsedHighlight(it.text, it.note, it.location, "$key#${hash(it.text)}") })
    }

    private class MutableHighlight(val text: String, var note: String, val location: String)

    /** A shared text: first line "Title | Author" files it under a book, last line "Note: ..." is your note. */
    fun parseIncoming(text: String): Incoming {
        var lines = text.split(Regex("\\r?\\n")).map { it.trim() }.filter { it.isNotEmpty() }
        var title = INBOX
        var author = ""
        if (lines.size > 1 && lines[0].contains("|")) {
            val parts = lines[0].split("|")
            title = parts[0].trim().ifEmpty { INBOX }
            author = parts.drop(1).joinToString("|").trim()
            lines = lines.drop(1)
        }
        var note = ""
        val last = lines.lastOrNull() ?: ""
        val m = NOTE_LINE.find(last)
        if (m != null && lines.size > 1) {
            note = m.groupValues[1].trim()
            lines = lines.dropLast(1)
        }
        val quote = lines.joinToString(" ").replace(Regex("\\s+"), " ").trim()
        return Incoming(title, author, quote, note.replace(Regex("\\s+"), " "))
    }

    /** Writes a book back out in the bot's format. */
    fun toMarkdown(title: String, author: String, highlights: List<Triple<String, String, String>>): String = buildString {
        append("# ").append(title).append('\n')
        if (author.isNotBlank()) append("- Author: ").append(author).append('\n')
        append("\n## Highlights\n")
        for ((text, note, location) in highlights) {
            append("- ").append(text)
            if (location.isNotBlank()) append(" (").append(location).append(')')
            append('\n')
            if (note.isNotBlank()) append("    - Note: ").append(note).append('\n')
        }
    }

    fun slug(s: String): String {
        val out = Normalizer.normalize(s, Normalizer.Form.NFC).lowercase(Locale.ROOT)
            .replace(Regex("[^\\p{L}\\p{N}]+"), "-").replace(Regex("^-+|-+$"), "").take(80)
        return out.ifEmpty { "inbox" }
    }

    /** djb2 over UTF-16 code units, in base 36: the same as the bot's hash(). */
    fun hash(s: String): String {
        var h = 5381
        for (c in s) h = (h shl 5) + h + c.code
        return (h.toLong() and 0xffffffffL).toString(36)
    }

    fun shortId(id: String): String = hash(id) + hash(id.reversed())

    /** Lower case without accents, so "ca phe" finds "cà phê". */
    fun fold(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
            .replace('đ', 'd').replace('Đ', 'd').lowercase(Locale.ROOT)

    /** Every word must appear in the text, note, title or author. */
    fun matches(query: String, vararg fields: String): Boolean {
        val words = fold(query).split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return true
        val hay = fold(fields.joinToString(" "))
        return words.all { hay.contains(it) }
    }

    fun norm(s: String): String = s.replace(Regex("\\s+"), " ").trim().lowercase(Locale.ROOT)
}
