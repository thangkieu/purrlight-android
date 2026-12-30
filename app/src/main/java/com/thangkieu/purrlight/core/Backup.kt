package com.thangkieu.purrlight.core

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class BackupHighlight(
    val text: String,
    val note: String,
    val location: String,
    val createdAt: Long,
    val review: ReviewState,
    val lastSent: Long?,
    val lastGrade: String?,
)

data class BackupBook(
    val key: String,
    val title: String,
    val author: String,
    val createdAt: Long,
    val highlights: List<BackupHighlight>,
)

/** [doneDays] are the days you finished a set, for the streak. Null in backups from before they were included. */
data class BackupData(val savedAt: Long, val books: List<BackupBook>, val doneDays: List<Long>? = null) {
    val highlightCount get() = books.sumOf { it.highlights.size }
}

class WrongPassphrase : Exception("That passphrase doesn't open this backup.")
class NotABackup : Exception("That file isn't a Purrlight backup.")

/** Purrlight's backup file: JSON, optionally locked with a passphrase (AES-GCM, key from PBKDF2). */
object BackupFormat {
    private const val APP = "purrlight"
    private const val ITERATIONS = 120_000

    fun fileName(savedAt: Long): String {
        val f = SimpleDateFormat("yyyy-MM-dd-HHmmss", Locale.ROOT).apply { timeZone = TimeZone.getDefault() }
        return "purrlight-backup-${f.format(Date(savedAt))}.json"
    }

    fun toJson(data: BackupData): String {
        val books = JSONArray()
        for (b in data.books) {
            val hs = JSONArray()
            for (h in b.highlights) {
                hs.put(
                    JSONObject()
                        .put("text", h.text).put("note", h.note).put("location", h.location)
                        .put("createdAt", h.createdAt)
                        .put("interval", h.review.interval).put("ease", h.review.ease).put("reps", h.review.reps)
                        .put("dueDay", h.review.dueDay ?: JSONObject.NULL)
                        .put("fav", h.review.fav)
                        .put("lastSent", h.lastSent ?: JSONObject.NULL)
                        .put("lastGrade", h.lastGrade ?: JSONObject.NULL),
                )
            }
            books.put(
                JSONObject().put("key", b.key).put("title", b.title).put("author", b.author)
                    .put("createdAt", b.createdAt).put("highlights", hs),
            )
        }
        return JSONObject().put("app", APP).put("version", 1).put("savedAt", data.savedAt).put("books", books)
            .apply { data.doneDays?.let { put("doneDays", JSONArray(it)) } }.toString()
    }

    fun fromJson(text: String): BackupData {
        val o = runCatching { JSONObject(text) }.getOrNull() ?: throw NotABackup()
        if (o.optString("app") != APP || o.optBoolean("encrypted")) throw NotABackup()
        val books = o.getJSONArray("books")
        val doneDays = o.optJSONArray("doneDays")
        return BackupData(
            savedAt = o.optLong("savedAt"),
            books = (0 until books.length()).map { i ->
                val b = books.getJSONObject(i)
                val hs = b.getJSONArray("highlights")
                BackupBook(
                    key = b.getString("key"),
                    title = b.optString("title"),
                    author = b.optString("author"),
                    createdAt = b.optLong("createdAt"),
                    highlights = (0 until hs.length()).map { j ->
                        val h = hs.getJSONObject(j)
                        BackupHighlight(
                            text = h.getString("text"),
                            note = h.optString("note"),
                            location = h.optString("location"),
                            createdAt = h.optLong("createdAt"),
                            review = ReviewState(
                                interval = h.optInt("interval"),
                                ease = h.optDouble("ease", 2.5),
                                reps = h.optInt("reps"),
                                dueDay = if (h.isNull("dueDay")) null else h.optLong("dueDay"),
                                fav = h.optBoolean("fav"),
                            ),
                            lastSent = if (h.isNull("lastSent")) null else h.optLong("lastSent"),
                            lastGrade = if (h.isNull("lastGrade")) null else h.optString("lastGrade"),
                        )
                    },
                )
            },
            doneDays = doneDays?.let { d -> (0 until d.length()).map { d.getLong(it) } },
        )
    }

    fun isEncrypted(text: String): Boolean =
        runCatching { JSONObject(text).let { it.optString("app") == APP && it.optBoolean("encrypted") } }.getOrDefault(false)

    /** The whole backup as a file's text, locked when a passphrase is given. */
    fun write(data: BackupData, passphrase: String?): String {
        val plain = toJson(data)
        if (passphrase.isNullOrEmpty()) return plain
        val rnd = SecureRandom()
        val salt = ByteArray(16).also { rnd.nextBytes(it) }
        val iv = ByteArray(12).also { rnd.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(passphrase, salt, ITERATIONS), GCMParameterSpec(128, iv))
        val sealed = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val b64 = Base64.getEncoder()
        return JSONObject()
            .put("app", APP).put("version", 1).put("encrypted", true).put("savedAt", data.savedAt)
            .put("kdf", "PBKDF2WithHmacSHA256").put("iterations", ITERATIONS)
            .put("salt", b64.encodeToString(salt)).put("iv", b64.encodeToString(iv))
            .put("data", b64.encodeToString(sealed))
            .toString()
    }

    /** Reads a backup file's text. A locked one needs its passphrase. */
    fun read(text: String, passphrase: String?): BackupData {
        if (!isEncrypted(text)) return fromJson(text)
        if (passphrase.isNullOrEmpty()) throw WrongPassphrase()
        val o = JSONObject(text)
        val b64 = Base64.getDecoder()
        val salt = b64.decode(o.getString("salt"))
        val iv = b64.decode(o.getString("iv"))
        val sealed = b64.decode(o.getString("data"))
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(passphrase, salt, o.optInt("iterations", ITERATIONS)), GCMParameterSpec(128, iv))
        val plain = try {
            cipher.doFinal(sealed)
        } catch (e: Exception) {
            throw WrongPassphrase()
        }
        return fromJson(plain.toString(Charsets.UTF_8))
    }

    private fun key(passphrase: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, 256)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }
}

/**
 * What you had before each of your last restores. "Go back" takes the newest one, so restoring twice in a row still
 * leads back to where you began.
 */
class SafetyCopies(private val folder: File) {
    /** The oldest first. Before 1.2.0 Purrlight kept just one, without a time in its name. */
    fun all(): List<File> = folder.listFiles().orEmpty()
        .mapNotNull { f -> NAME.matchEntire(f.name)?.let { f to timeOf(it) } }
        .sortedBy { it.second }.map { it.first }

    /** The newest one that can be read, and its file. */
    fun newest(): Pair<File, BackupData>? = all().asReversed().firstNotNullOfOrNull { f ->
        runCatching { f to BackupFormat.fromJson(f.readText()) }.getOrNull()
    }

    /** Keeps [data] as the newest copy. Call [prune] once the restore went through. */
    fun add(data: BackupData, now: Long = System.currentTimeMillis()) {
        val last = all().lastOrNull()?.let { NAME.matchEntire(it.name) }?.let(::timeOf) ?: 0
        val file = File(folder, "before-restore-${maxOf(now, last + 1)}.json")
        // Written under another name first, so a full phone can't leave half a copy behind.
        val part = File(file.path + ".part")
        try {
            part.writeText(BackupFormat.toJson(data))
            check(part.renameTo(file)) { "Couldn't keep ${file.name}" }
        } finally {
            part.delete()
        }
    }

    /** Removes the oldest so only the last five stay. */
    fun prune() = all().dropLast(KEEP).forEach { it.delete() }

    private fun timeOf(name: MatchResult) = name.groupValues[1].toLongOrNull() ?: 0

    companion object {
        const val KEEP = 5
        private val NAME = Regex("before-restore(?:-(\\d{1,18}))?\\.json")
    }
}

/** The bot's schedule file, _state/reviews.json: one entry per highlight's short id. */
object BotReviews {
    data class Entry(val state: ReviewState, val lastSent: Long?)

    /** True when the text looks like the bot's reviews.json. */
    fun looksLikeReviews(text: String): Boolean = runCatching {
        val o = JSONObject(text)
        val first = o.keys().asSequence().firstOrNull() ?: return@runCatching true
        o.optJSONObject(first)?.has("ease") == true
    }.getOrDefault(false)

    fun parse(text: String): Map<String, Entry> {
        val o = JSONObject(text)
        val out = HashMap<String, Entry>()
        for (sid in o.keys()) {
            val r = o.optJSONObject(sid) ?: continue
            out[sid] = Entry(
                ReviewState(
                    interval = r.optInt("interval"),
                    ease = r.optDouble("ease", 2.5),
                    reps = r.optInt("reps"),
                    // The bot's day numbers are days in Singapore time since 1970, the same as epoch days there.
                    dueDay = if (r.has("dueDay") && !r.isNull("dueDay")) r.optLong("dueDay") else null,
                    fav = r.optBoolean("fav"),
                ),
                lastSent = if (r.has("lastSent") && !r.isNull("lastSent")) r.optLong("lastSent") else null,
            )
        }
        return out
    }
}
