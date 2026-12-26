package com.thangkieu.purrlight.data

import com.thangkieu.purrlight.core.BackupData
import com.thangkieu.purrlight.core.BackupFormat

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * One Purrlight backup file in Drive. The counts and the device come from labels Purrlight puts on the file when it
 * saves it. [device] is null for backups from before they had that label. [here] means this phone made it.
 */
data class DriveFile(
    val id: String, val name: String, val createdAt: Long, val highlights: Int?, val books: Int?, val locked: Boolean,
    val device: String? = null, val here: Boolean = false,
)

/** What came back when Purrlight asked Google for Drive access. */
sealed interface DriveAuth {
    data class Token(val token: String) : DriveAuth
    /** Google needs to show its permission screen first. */
    data class NeedsYou(val intent: PendingIntent) : DriveAuth
    data class Failed(val message: String) : DriveAuth
}

/** Drive said no. [reason] is Google's own word for why, like storageQuotaExceeded. */
class DriveError(val code: Int, val reason: String? = null) : Exception("Drive answered $code $reason")

/**
 * Backups in your Google Drive. Purrlight asks only for drive.file, so it can see the files and the folder it makes
 * and nothing else in your Drive. Everything goes straight from the phone to Google; there's no Purrlight server.
 */
object DriveBackup {
    const val SCOPE = "https://www.googleapis.com/auth/drive.file"
    const val FOLDER = "Purrlight backups"
    const val KEEP = 5
    private const val API = "https://www.googleapis.com/drive/v3"
    // Google takes at most 5 MB in a single request, and a big locked library can go past that.
    private const val UPLOAD = "https://www.googleapis.com/upload/drive/v3/files?uploadType=resumable&fields=id"
    private const val JSON_TYPE = "application/json; charset=UTF-8"
    private const val FOLDER_TYPE = "application/vnd.google-apps.folder"

    /** What to tell you when talking to Drive went wrong. */
    fun problem(e: Throwable): String = when {
        e is DriveError && e.reason == "storageQuotaExceeded" -> "Your Google storage is full, so the backup wasn't saved. Free up some space and try again."
        e is DriveError && (e.code == 429 || e.reason in BUSY) -> "Google Drive is busy right now. Try again in a few minutes."
        e is DriveError && e.reason == "accessNotConfigured" -> "Google Drive isn't set up for Purrlight yet (the Drive API is off)."
        e is DriveError && (e.code == 401 || e.code == 403) -> "Google Drive turned Purrlight away (code ${e.code}). Try Disconnect, then Connect again."
        e is DriveError && e.code == 404 -> "That's no longer in your Drive. Tap Show to look again."
        e is DriveError -> "Google Drive had a problem (code ${e.code}). Try again in a bit."
        e is IOException -> "Purrlight couldn't reach Google Drive. Check your connection and try again."
        else -> "Something went wrong with the Drive backup. Try again."
    }

    private val BUSY = setOf("rateLimitExceeded", "userRateLimitExceeded")

    /** What you call this phone, to tell its backups from those of your others. */
    fun deviceName(context: Context): String =
        Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)?.trim()?.ifBlank { null } ?: Build.MODEL

    /** Drops a token Google no longer accepts, so the next [authorize] gets a new one. */
    suspend fun forget(context: Context, token: String) {
        runCatching { Identity.getAuthorizationClient(context).clearToken(ClearTokenRequest.builder().setToken(token).build()).await() }
    }

    private fun request() = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(SCOPE))).build()

    /** Asks Google for a Drive token. Once you've said yes, this comes back without showing anything. */
    suspend fun authorize(context: Context): DriveAuth = try {
        val r: AuthorizationResult = Identity.getAuthorizationClient(context).authorize(request()).await()
        val pending = r.pendingIntent
        val token = r.accessToken
        when {
            r.hasResolution() && pending != null -> DriveAuth.NeedsYou(pending)
            token != null -> DriveAuth.Token(token)
            else -> DriveAuth.Failed("Google didn't give Purrlight access to Drive. Try again.")
        }
    } catch (e: ApiException) {
        DriveAuth.Failed(explain(e))
    } catch (e: Exception) {
        DriveAuth.Failed("Purrlight couldn't reach Google. Check your connection and try again.")
    }

    /** Reads the answer from Google's permission screen. */
    fun afterConsent(context: Context, data: Intent?): DriveAuth {
        if (data == null) return DriveAuth.Failed("Google Drive isn't connected.")
        return try {
            val token = Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data).accessToken
            if (token != null) DriveAuth.Token(token) else DriveAuth.Failed("Google didn't give Purrlight access to Drive. Try again.")
        } catch (e: ApiException) {
            DriveAuth.Failed(explain(e))
        }
    }

    private fun explain(e: ApiException): String = when (e.statusCode) {
        CommonStatusCodes.DEVELOPER_ERROR -> "Google Drive isn't set up for Purrlight yet (Google's code 10)."
        CommonStatusCodes.CANCELED, 12501 -> "Google Drive isn't connected."
        CommonStatusCodes.NETWORK_ERROR -> "Purrlight couldn't reach Google. Check your connection and try again."
        else -> "Purrlight couldn't connect to Google Drive (Google's code ${e.statusCode})."
    }

    /** The email of the Google account, to show in Settings. Null if Google doesn't say. */
    suspend fun email(token: String): String? = withContext(Dispatchers.IO) {
        runCatching { JSONObject(call("GET", "$API/about?fields=user(emailAddress)", token)).getJSONObject("user").optString("emailAddress").ifBlank { null } }.getOrNull()
    }

    /** Finds the "Purrlight backups" folder Purrlight made before, or makes it. */
    suspend fun folder(token: String): String = withContext(Dispatchers.IO) {
        val q = "name = '$FOLDER' and mimeType = '$FOLDER_TYPE' and trashed = false"
        val found = JSONObject(call("GET", "$API/files?q=${enc(q)}&fields=files(id)&orderBy=createdTime&spaces=drive", token)).getJSONArray("files")
        if (found.length() > 0) return@withContext found.getJSONObject(0).getString("id")
        val body = JSONObject().put("name", FOLDER).put("mimeType", FOLDER_TYPE).toString().toByteArray()
        JSONObject(call("POST", "$API/files?fields=id", token, body, JSON_TYPE)).getString("id")
    }

    /**
     * Drive takes at most 124 bytes for a label and its value together. This leaves room for the label, without
     * cutting a letter in two.
     */
    internal fun labelFor(name: String): String {
        var end = name.length
        while (name.substring(0, end).toByteArray().size > 100) end = name.offsetByCodePoints(end, -1)
        return name.substring(0, end)
    }

    /**
     * Saves one backup file (already written, and locked if you chose that), then removes the oldest from [device] so
     * only its last five stay. Returns how many it has there.
     */
    suspend fun upload(token: String, data: BackupData, fileText: String, locked: Boolean, device: String, deviceName: String): Int = withContext(Dispatchers.IO) {
        val folder = folder(token)
        val meta = JSONObject()
            .put("name", BackupFormat.fileName(data.savedAt))
            .put("mimeType", "application/json")
            .put("parents", JSONArray().put(folder))
            .put(
                "appProperties",
                JSONObject().put("app", "purrlight").put("highlights", data.highlightCount.toString())
                    .put("books", data.books.size.toString()).put("locked", locked.toString())
                    .put("device", device).put("deviceName", labelFor(deviceName)),
            )
        // The first call says what is coming and gets an address for it; the second sends the file there.
        val body = fileText.toByteArray()
        val address = exchange(
            "POST", UPLOAD, token, meta.toString().toByteArray(), JSON_TYPE,
            mapOf("X-Upload-Content-Type" to "application/json", "X-Upload-Content-Length" to body.size.toString()),
        ) { it.getHeaderField("Location") ?: throw DriveError(it.responseCode, "noUploadAddress") }
        exchange("PUT", address, token, body, "application/json", wait = 120_000) { }
        // The new one is safe in Drive now. Only this phone's own old ones go: another phone's, or one from before
        // the label, may be the copy you need. If tidying up fails, the backup itself still went through.
        runCatching {
            val mine = list(token, device, folder).filter { it.here }
            mine.drop(KEEP).forEach { runCatching { call("DELETE", "$API/files/${it.id}", token) } }
            minOf(mine.size, KEEP)
        }.getOrDefault(1)
    }

    /** The backups in the folder from all your phones, newest first. [device] is this one's id. */
    suspend fun list(token: String, device: String, folderId: String? = null): List<DriveFile> = withContext(Dispatchers.IO) {
        val folder = folderId ?: folder(token)
        val q = "'$folder' in parents and trashed = false and mimeType != '$FOLDER_TYPE'"
        val files = mutableListOf<JSONObject>()
        var page = ""
        do {
            val o = JSONObject(
                call("GET", "$API/files?q=${enc(q)}&orderBy=createdTime%20desc&pageSize=100&spaces=drive&fields=nextPageToken,files(id,name,createdTime,appProperties)$page", token),
            )
            val found = o.getJSONArray("files")
            (0 until found.length()).mapTo(files) { found.getJSONObject(it) }
            val next = o.optString("nextPageToken")
            page = "&pageToken=" + enc(next)
        } while (next.isNotBlank())
        files.map { o ->
            val props = o.optJSONObject("appProperties")
            DriveFile(
                id = o.getString("id"),
                name = o.optString("name"),
                createdAt = runCatching { Instant.parse(o.getString("createdTime")).toEpochMilli() }.getOrDefault(0L),
                highlights = props?.optString("highlights")?.toIntOrNull(),
                books = props?.optString("books")?.toIntOrNull(),
                locked = props?.optString("locked") == "true",
                device = props?.optString("deviceName")?.ifBlank { null },
                here = props?.optString("device") == device,
            )
        }.filter { it.name.startsWith("purrlight-backup-") && it.name.endsWith(".json") }
    }

    /** Downloads one backup file's text. */
    suspend fun read(token: String, id: String): String = withContext(Dispatchers.IO) {
        call("GET", "$API/files/$id?alt=media", token)
    }

    /** Tells Google that Purrlight no longer has access. Your backups stay in Drive. */
    suspend fun revoke(token: String) = withContext(Dispatchers.IO) {
        runCatching { call("POST", "https://oauth2.googleapis.com/revoke?token=${enc(token)}", null, ByteArray(0), "application/x-www-form-urlencoded") }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

    private fun call(method: String, url: String, token: String?, body: ByteArray? = null, type: String? = null): String =
        exchange(method, url, token, body, type) { c -> c.inputStream.use { it.readBytes().decodeToString() } }

    /** One request. [read] gets the answer once Drive has said yes. */
    private fun <T> exchange(
        method: String, url: String, token: String?, body: ByteArray? = null, type: String? = null,
        headers: Map<String, String> = emptyMap(), wait: Int = 30_000, read: (HttpURLConnection) -> T,
    ): T {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = method
            c.connectTimeout = 15_000
            c.readTimeout = wait
            headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
            if (token != null) c.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                c.doOutput = true
                if (type != null) c.setRequestProperty("Content-Type", type)
                c.setFixedLengthStreamingMode(body.size)
                c.outputStream.use { it.write(body) }
            }
            val code = c.responseCode
            if (code !in 200..299) throw DriveError(code, reason(c))
            return read(c)
        } finally {
            c.disconnect()
        }
    }

    private fun reason(c: HttpURLConnection): String? = runCatching {
        val text = c.errorStream.use { it.readBytes().decodeToString() }
        JSONObject(text).getJSONObject("error").getJSONArray("errors").getJSONObject(0).getString("reason")
    }.getOrNull()

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { c ->
        addOnSuccessListener { c.resume(it) }
        addOnFailureListener { c.resumeWithException(it) }
        addOnCanceledListener { c.cancel() }
    }
}
