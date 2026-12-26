package com.thangkieu.purrlight.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.thangkieu.purrlight.core.BackupData
import com.thangkieu.purrlight.core.BackupFormat
import com.thangkieu.purrlight.core.Grade
import com.thangkieu.purrlight.core.NotABackup
import com.thangkieu.purrlight.core.SafetyCopies
import com.thangkieu.purrlight.core.WrongPassphrase
import com.thangkieu.purrlight.data.BackupFiles
import com.thangkieu.purrlight.data.BookEntity
import com.thangkieu.purrlight.data.BookRow
import com.thangkieu.purrlight.data.DriveAuth
import com.thangkieu.purrlight.data.DriveBackup
import com.thangkieu.purrlight.data.DriveError
import com.thangkieu.purrlight.data.DriveFile
import com.thangkieu.purrlight.data.HighlightEntity
import com.thangkieu.purrlight.data.Repository
import com.thangkieu.purrlight.data.Settings
import com.thangkieu.purrlight.reminders.Reminders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Where you are in the app. The first three are the tabs. */
sealed interface Screen {
    data object Review : Screen
    data object Library : Screen
    data object Settings : Screen
    data class Book(val id: Long) : Screen
    data class Edit(val id: Long) : Screen
    data class Add(val bookId: Long? = null, val title: String = "", val author: String = "", val text: String = "", val note: String = "") : Screen
    data object Backup : Screen
    data object Import : Screen
}

/** What a backup file held, read but not restored yet. */
sealed interface Opened {
    data class Ready(val data: BackupData) : Opened
    /** Locked, and the saved passphrase (if any) didn't open it. */
    data class Locked(val text: String) : Opened
    data class Problem(val message: String) : Opened
}

const val WEEK_MS = 7L * 24 * 60 * 60 * 1000

class MainViewModel(app: Application) : AndroidViewModel(app) {
    val repo = Repository.get(app)
    private val app get() = getApplication<Application>()

    val settings: StateFlow<Settings?> = repo.settingsStore.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val set: StateFlow<List<HighlightEntity>> = repo.dao.todaysSet().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val bookRows: StateFlow<List<BookRow>> = repo.dao.bookRows().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val books: StateFlow<List<BookEntity>> = repo.dao.books().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val highlights: StateFlow<List<HighlightEntity>> = repo.dao.highlights().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Short messages shown at the bottom of the screen. */
    val message = MutableStateFlow<String?>(null)
    fun say(text: String) { message.value = text }

    /** The way back through the screens you opened. */
    val stack = mutableStateListOf<Screen>(Screen.Review)
    fun go(s: Screen) { stack.add(s) }
    fun back(): Boolean = if (stack.size > 1) { stack.removeAt(stack.lastIndex); true } else false
    fun tab(s: Screen) { stack.clear(); stack.add(s) }

    /** A highlight opened from the reminder or the widget, to show first on Review. */
    val focus = MutableStateFlow<Long?>(null)

    fun today() = repo.today()

    fun refreshSet() = viewModelScope.launch(Dispatchers.IO) { repo.ensureSet() }

    suspend fun rate(id: Long, grade: Grade): Int = withContext(Dispatchers.IO) {
        if (focus.value == id) focus.value = null
        val days = repo.rate(id, grade)
        Reminders.dismiss(app)
        days
    }

    fun again() = viewModelScope.launch(Dispatchers.IO) { repo.again() }
    fun setFav(id: Long, fav: Boolean) = viewModelScope.launch(Dispatchers.IO) { repo.setFav(id, fav) }

    fun addHighlight(bookId: Long?, title: String, author: String, text: String, note: String) = viewModelScope.launch(Dispatchers.IO) {
        repo.addHighlight(bookId, title, author, text, note)
        repo.settingsStore.setStarted()
        repo.ensureSet()
    }

    fun updateHighlight(id: Long, text: String, note: String) = viewModelScope.launch(Dispatchers.IO) { repo.updateHighlight(id, text, note) }
    fun deleteHighlight(id: Long) = viewModelScope.launch(Dispatchers.IO) { repo.deleteHighlight(id) }
    fun deleteBook(id: Long) = viewModelScope.launch(Dispatchers.IO) { repo.deleteBook(id); repo.ensureSet() }
    fun startEmpty() = viewModelScope.launch(Dispatchers.IO) { repo.startEmpty() }
    fun addSamples() = viewModelScope.launch(Dispatchers.IO) { repo.addSamples() }
    fun addSamplesIfEmpty() = viewModelScope.launch(Dispatchers.IO) { if (repo.dao.count() == 0) repo.addSamples() }
    fun openFirstBook() = viewModelScope.launch { repo.dao.allBooks().minByOrNull { it.title }?.let { go(Screen.Book(it.id)) } }
    fun openFirstHighlight() = viewModelScope.launch { repo.dao.allHighlights().firstOrNull { it.note.isNotBlank() }?.let { go(Screen.Edit(it.id)) } }

    suspend fun highlight(id: Long): HighlightEntity? = withContext(Dispatchers.IO) { repo.dao.highlight(id) }

    /** Reads the files you picked and imports what it can. Returns the summary to show. */
    suspend fun importUris(uris: List<Uri>): String = withContext(Dispatchers.IO) {
        val files = uris.mapNotNull { u -> BackupFiles.read(app, u)?.let { BackupFiles.name(app, u) to it } }
        if (files.isEmpty()) return@withContext "Purrlight couldn't open those files."
        val r = repo.importFiles(files)
        repo.ensureSet()
        r.summary()
    }

    suspend fun exportZip(uri: Uri): Boolean = withContext(Dispatchers.IO) { BackupFiles.writeZip(app, uri, repo.exportMarkdown()) }

    // Settings.

    fun setHour(h: Int) = viewModelScope.launch(Dispatchers.IO) {
        repo.settingsStore.setHour(h)
        Reminders.schedule(app, ((h % 24) + 24) % 24)
    }
    fun setCount(n: Int) = viewModelScope.launch(Dispatchers.IO) { repo.settingsStore.setCount(n) }
    fun setReminder(on: Boolean) = viewModelScope.launch(Dispatchers.IO) { repo.settingsStore.setReminder(on) }
    fun setTheme(t: String) = viewModelScope.launch { repo.settingsStore.setTheme(t) }
    fun setColor(c: String) = viewModelScope.launch(Dispatchers.IO) { repo.settingsStore.setColor(c); com.thangkieu.purrlight.widgets.Widgets.refresh(app) }
    fun setLock(on: Boolean) = viewModelScope.launch { repo.settingsStore.setLock(on) }
    fun setPassphrase(p: String?) = viewModelScope.launch {
        repo.settingsStore.setPassphrase(p)
        repo.settingsStore.setLock(!p.isNullOrEmpty())
    }

    // Backups on the phone.

    private suspend fun lockWith(): String? {
        val s = repo.settingsStore.current()
        return if (s.lockBackups && !s.passphrase.isNullOrEmpty()) s.passphrase else null
    }

    suspend fun backupText(): Pair<BackupData, String> {
        val data = repo.backupData()
        return data to BackupFormat.write(data, lockWith())
    }

    suspend fun saveBackupTo(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val (data, text) = backupText()
        val ok = BackupFiles.write(app, uri, text)
        if (ok) repo.settingsStore.setLastBackup(data.savedAt)
        ok
    }

    /** Opens a backup's text with the saved passphrase, or says it needs one. */
    suspend fun open(text: String, passphrase: String? = null): Opened = withContext(Dispatchers.Default) {
        try {
            Opened.Ready(BackupFormat.read(text, passphrase ?: repo.settingsStore.current().passphrase))
        } catch (e: WrongPassphrase) {
            if (passphrase != null) Opened.Problem("That passphrase doesn't open this backup.") else Opened.Locked(text)
        } catch (e: NotABackup) {
            Opened.Problem("That file isn't a Purrlight backup.")
        } catch (e: Exception) {
            Opened.Problem("Purrlight couldn't read that backup.")
        }
    }

    suspend fun readFile(uri: Uri): Opened {
        val text = withContext(Dispatchers.IO) { BackupFiles.read(app, uri) } ?: return Opened.Problem("Purrlight couldn't open that file.")
        return open(text)
    }

    private val safety = SafetyCopies(app.filesDir)

    /** What you had before the last restore, if there's a copy. */
    suspend fun readSafetyCopy(): BackupData? = withContext(Dispatchers.IO) { safety.newest()?.second }

    /**
     * Keeps your current library as a safety copy, then replaces it with the backup's. Going back uses up the newest
     * copy, so doing it again undoes the restore before that one.
     */
    suspend fun restore(data: BackupData, fromSafetyCopy: Boolean): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            if (fromSafetyCopy) {
                val used = safety.newest()?.first
                repo.restore(data)
                used?.delete()
            } else {
                safety.add(repo.backupData())
                repo.restore(data)
                safety.prune()
            }
            true
        }.getOrDefault(false)
    }

    /** Turns the weekly phone copy on with a folder you picked, and saves the first one now. */
    suspend fun startWeekly(folder: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            app.contentResolver.takePersistableUriPermission(folder, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
        repo.settingsStore.setWeeklyFolder(folder.toString())
        backupToFolder(folder)
    }

    suspend fun stopWeekly() = withContext(Dispatchers.IO) {
        val old = repo.settingsStore.current().weeklyFolder
        repo.settingsStore.setWeeklyFolder(null)
        if (old != null) runCatching {
            app.contentResolver.releasePersistableUriPermission(Uri.parse(old), Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
    }

    private suspend fun backupToFolder(folder: Uri): Boolean {
        val (data, text) = backupText()
        val ok = BackupFiles.writeToFolder(app, folder, BackupFormat.fileName(data.savedAt), text)
        if (ok) repo.settingsStore.setLastBackup(data.savedAt)
        return ok
    }

    /** Runs when the app opens: saves the weekly phone copy if the last one is a week old and there's something to save. */
    fun weeklyBackupIfDue() = viewModelScope.launch(Dispatchers.IO) {
        val s = repo.settingsStore.current()
        val folder = s.weeklyFolder ?: return@launch
        if (System.currentTimeMillis() - s.lastBackupAt < WEEK_MS || repo.isEmpty()) return@launch
        backupToFolder(Uri.parse(folder))
    }

    // Google Drive. Each step takes a token from Google first; the screen shows Google's permission page when needed.

    suspend fun driveAuth(): DriveAuth = DriveBackup.authorize(app)
    fun afterConsent(data: Intent?): DriveAuth = DriveBackup.afterConsent(app, data)

    /** Google can hand out a token that has just run out. Throw that one away and try once more. */
    private suspend fun <T> withFreshToken(token: String, work: suspend (String) -> T): T = try {
        work(token)
    } catch (e: DriveError) {
        if (e.code != 401) throw e
        DriveBackup.forget(app, token)
        val again = DriveBackup.authorize(app) as? DriveAuth.Token ?: throw e
        work(again.token)
    }

    /**
     * Finishes connecting: remembers the account, turns the weekly backup on and saves the first copy, unless there's
     * nothing on this phone yet. Null when all went well.
     */
    suspend fun driveConnect(token: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            withFreshToken(token) {
                DriveBackup.folder(it)
                repo.settingsStore.setDrive(true, DriveBackup.email(it))
            }
            repo.settingsStore.setDriveWeekly(true)
        }.exceptionOrNull()?.let { return@withContext DriveBackup.problem(it) }
        if (repo.isEmpty()) null else driveBackupNow(token)
    }

    /** Saves a backup to Drive now. Null when it went through, otherwise what to tell you. */
    suspend fun driveBackupNow(token: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val (data, text) = backupText()
            val locked = BackupFormat.isEncrypted(text)
            val device = repo.settingsStore.deviceId()
            val count = withFreshToken(token) { DriveBackup.upload(it, data, text, locked, device, DriveBackup.deviceName(app)) }
            repo.settingsStore.setDriveSaved(data.savedAt, count)
        }.exceptionOrNull()?.let { e -> DriveBackup.problem(e).also { repo.settingsStore.setDriveProblem(it) } }
    }

    suspend fun driveList(token: String): Result<List<DriveFile>> = withContext(Dispatchers.IO) {
        runCatching { withFreshToken(token) { DriveBackup.list(it, repo.settingsStore.deviceId()) } }
            .recoverCatching { throw Exception(DriveBackup.problem(it)) }
    }

    suspend fun driveOpen(token: String, id: String): Opened {
        val text = withContext(Dispatchers.IO) { runCatching { withFreshToken(token) { DriveBackup.read(it, id) } } }
            .getOrElse { return Opened.Problem(DriveBackup.problem(it)) }
        return open(text)
    }

    fun setDriveWeekly(on: Boolean) = viewModelScope.launch { repo.settingsStore.setDriveWeekly(on) }

    /** Lets go of Drive. The backups already in Drive stay there. */
    suspend fun driveDisconnect() = withContext(Dispatchers.IO) {
        val auth = DriveBackup.authorize(app)
        if (auth is DriveAuth.Token) DriveBackup.revoke(auth.token)
        repo.settingsStore.clearDrive()
    }

    /**
     * Runs when the app opens: saves the weekly Drive backup if a week has passed. It never shows Google's screen;
     * if Google wants to ask again, that counts as a miss. True on the second miss in a row, so the screen can say so.
     */
    suspend fun driveWeeklyIfDue(): Boolean = withContext(Dispatchers.IO) {
        val s = repo.settingsStore.current()
        if (!s.driveConnected || !s.driveWeekly) return@withContext false
        if (System.currentTimeMillis() - s.driveLastAt < WEEK_MS || repo.isEmpty()) return@withContext false
        val problem = when (val a = DriveBackup.authorize(app)) {
            is DriveAuth.Token -> driveBackupNow(a.token)
            is DriveAuth.NeedsYou -> "Google wants you to say yes again. Tap Back up now."
            is DriveAuth.Failed -> a.message
        }
        if (problem != null) repo.settingsStore.setDriveProblem(problem)
        if (problem == null) false else repo.settingsStore.addDriveFail() == 2
    }
}
