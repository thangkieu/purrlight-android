package com.thangkieu.purrlight

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URL
import java.net.URLDecoder
import java.net.URLStreamHandler
import java.time.Instant

/** Stands in for Google Drive: answers the requests Purrlight makes, and keeps the files in memory. */
object FakeDrive {
    class Stored(val id: String, val meta: JSONObject, var body: ByteArray, val at: Long) {
        val name: String get() = meta.getString("name")
        val isFolder get() = meta.getString("mimeType").endsWith(".folder")
    }

    val files = linkedMapOf<String, Stored>()
    val backups get() = files.values.filter { !it.isFolder }

    /** Every request's method, and "create" for the one that starts a new backup, in order. */
    val asked = mutableListOf<String>()

    /** When set, looks at each request ("PUT", "DELETE"...) and can turn it away with a code and Google's reason. */
    var refuse: ((String) -> Pair<Int, String>?)? = null
    var offline = false

    private val coming = mutableMapOf<String, JSONObject>()
    private var count = 0
    private const val PAGE = 4

    init {
        // Java allows this once, for the whole test run. Everything but https stays as it was.
        URL.setURLStreamHandlerFactory { kind ->
            if (kind != "https") null else object : URLStreamHandler() {
                override fun openConnection(u: URL) = Request(u)
                override fun openConnection(u: URL, p: Proxy) = Request(u)
            }
        }
    }

    fun clear() {
        files.clear()
        coming.clear()
        asked.clear()
        refuse = null
        offline = false
    }

    private fun keep(meta: JSONObject, body: ByteArray): JSONObject {
        val id = "file${++count}"
        files[id] = Stored(id, meta, body, count.toLong())
        return JSONObject().put("id", id)
    }

    private fun describe(f: Stored) = JSONObject(f.meta.toString()).put("id", f.id).put("createdTime", Instant.ofEpochSecond(f.at).toString())

    /** A page at a time, as Drive does. */
    private fun find(url: String): JSONObject {
        val q = URLDecoder.decode(url.substringAfter("q=").substringBefore('&'), "UTF-8")
        val found = files.values.filter { f ->
            if ("in parents" in q) !f.isFolder && f.meta.optJSONArray("parents")?.getString(0) == q.split("'")[1] else f.isFolder
        }
        val from = url.substringAfter("pageToken=", "0").toInt()
        val sorted = if ("desc" in url) found.sortedByDescending { it.at } else found.sortedBy { it.at }
        val answer = JSONObject().put("files", JSONArray(sorted.drop(from).take(PAGE).map(::describe)))
        return if (from + PAGE < found.size) answer.put("nextPageToken", "${from + PAGE}") else answer
    }

    private class Request(url: URL) : HttpURLConnection(url) {
        private val sent = ByteArrayOutputStream()
        private var address: String? = null
        private var no: Pair<Int, String>? = null
        private val answer: ByteArray by lazy { answer() }

        private fun answer(): ByteArray {
            if (offline) throw IOException("No connection")
            val u = url.toString()
            val id = url.path.substringAfterLast('/')
            val body = sent.toByteArray()
            asked += if ("uploadType=resumable" in u) "create" else requestMethod
            no = refuse?.invoke(requestMethod) ?: if ("alt=media" in u && id !in files) 404 to "notFound" else null
            no?.let { (_, why) ->
                return JSONObject().put("error", JSONObject().put("errors", JSONArray().put(JSONObject().put("reason", why)))).toString().toByteArray()
            }
            return when {
                requestMethod == "PUT" -> keep(coming.remove(u.substringAfter("session="))!!, body)
                requestMethod == "DELETE" -> { files.remove(id); JSONObject() }
                "uploadType=resumable" in u -> {
                    val session = "${++count}"
                    coming[session] = JSONObject(body.decodeToString())
                    address = "https://www.googleapis.com/upload?session=$session"
                    JSONObject()
                }
                "alt=media" in u -> return files.getValue(id).body
                requestMethod == "POST" -> keep(JSONObject(body.decodeToString()), ByteArray(0))
                url.path.endsWith("/about") -> JSONObject().put("user", JSONObject().put("emailAddress", "me@example.com"))
                else -> find(u)
            }.toString().toByteArray()
        }

        override fun getOutputStream() = sent
        override fun getResponseCode(): Int { answer; return no?.first ?: 200 }
        override fun getInputStream() = ByteArrayInputStream(answer)
        override fun getErrorStream() = if (no != null) ByteArrayInputStream(answer) else null
        override fun getHeaderField(name: String?) = if (name == "Location") address else null
        override fun connect() {}
        override fun disconnect() {}
        override fun usingProxy() = false
    }
}
