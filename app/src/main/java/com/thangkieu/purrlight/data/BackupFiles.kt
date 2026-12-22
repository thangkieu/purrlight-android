package com.thangkieu.purrlight.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Backup files on the phone: ones you save or open with Android's file screens, the weekly folder, and the safety copy. */
object BackupFiles {
    private const val KEEP = 5

    /** The copy of your library saved just before a restore, so you can undo it. */
    fun safetyFile(context: Context) = File(context.filesDir, "before-restore.json")

    fun write(context: Context, uri: Uri, text: String): Boolean = runCatching {
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) } != null
    }.getOrDefault(false)

    fun read(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
    }.getOrNull()

    /** The file's name as Android shows it, for import messages. */
    fun name(context: Context, uri: Uri): String = runCatching {
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/') ?: "file"

    /** Every book as a markdown file in one zip. */
    fun writeZip(context: Context, uri: Uri, files: List<Pair<String, String>>): Boolean = runCatching {
        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
            ZipOutputStream(out).use { zip ->
                val used = HashSet<String>()
                for ((name, text) in files) {
                    var n = name
                    var i = 2
                    while (!used.add(n)) n = name.removeSuffix(".md") + "-" + (i++) + ".md"
                    zip.putNextEntry(ZipEntry(n))
                    zip.write(text.toByteArray())
                    zip.closeEntry()
                }
            }
        } != null
    }.getOrDefault(false)

    /** Saves a new file into the weekly folder and removes the oldest so only the last five stay. */
    fun writeToFolder(context: Context, folder: Uri, name: String, text: String): Boolean = runCatching {
        val parent = DocumentsContract.buildDocumentUriUsingTree(folder, DocumentsContract.getTreeDocumentId(folder))
        val doc = DocumentsContract.createDocument(context.contentResolver, parent, "application/json", name) ?: return false
        if (!write(context, doc, text)) return false
        prune(context, folder)
        true
    }.getOrDefault(false)

    private fun prune(context: Context, folder: Uri) {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(folder, DocumentsContract.getTreeDocumentId(folder))
        val found = mutableListOf<Pair<String, String>>()
        context.contentResolver.query(
            children,
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null, null, null,
        )?.use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0) ?: continue
                val name = c.getString(1) ?: continue
                if (name.startsWith("purrlight-backup-") && name.endsWith(".json")) found += id to name
            }
        }
        // The names carry the date and time, so sorting by name puts the newest last.
        found.sortedBy { it.second }.dropLast(KEEP).forEach { (id, _) ->
            runCatching { DocumentsContract.deleteDocument(context.contentResolver, DocumentsContract.buildDocumentUriUsingTree(folder, id)) }
        }
    }
}
