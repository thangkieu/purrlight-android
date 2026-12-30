package com.thangkieu.purrlight.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.store by preferencesDataStore("settings")

data class Settings(
    /** The hour (0 to 23) when a new daily set is ready and the reminder comes. */
    val hour: Int = 8,
    /** How many highlights a day, 1 to 20. */
    val count: Int = 5,
    val reminder: Boolean = true,
    /** The day the current set was made for. */
    val setDay: Long = -1,
    /** Passphrase that locks Drive backups. Kept only on this phone. */
    val passphrase: String? = null,
    val lockBackups: Boolean = true,
    val driveEmail: String? = null,
    val driveConnected: Boolean = false,
    val lastBackupAt: Long = 0,
    /** True once you've imported or chosen to start empty. */
    val started: Boolean = false,
    /** "system", "light" or "dark". */
    val theme: String = "system",
    /** One of the Purr colours, by name. */
    val color: String = "clay",
    /** Back up to Drive once a week, when you open the app and a week has passed. */
    val driveWeekly: Boolean = false,
    val driveLastAt: Long = 0,
    /** Weekly Drive backups missed in a row (Google wanted to ask again, or no connection). */
    val driveFails: Int = 0,
    /** Why the last Drive backup didn't go through, or null when it did. */
    val driveProblem: String? = null,
    /** How many backups from this phone are in Drive. */
    val driveCount: Int = 0,
    /** A phone folder for a weekly copy, as a document tree address, or null when off. */
    val weeklyFolder: String? = null,
    /** Set days you finished, newest last, for the streak. */
    val doneDays: List<Long> = emptyList(),
)

class SettingsStore(private val context: Context) {
    private object K {
        val hour = intPreferencesKey("hour")
        val count = intPreferencesKey("count")
        val reminder = booleanPreferencesKey("reminder")
        val setDay = longPreferencesKey("set_day")
        val passphrase = stringPreferencesKey("passphrase")
        val lock = booleanPreferencesKey("lock_backups")
        val driveEmail = stringPreferencesKey("drive_email")
        val driveConnected = booleanPreferencesKey("drive_connected")
        val lastBackup = longPreferencesKey("last_backup")
        val started = booleanPreferencesKey("started")
        val theme = stringPreferencesKey("theme")
        val color = stringPreferencesKey("color")
        val driveWeekly = booleanPreferencesKey("drive_weekly")
        val driveLastAt = longPreferencesKey("drive_last_at")
        val driveFails = intPreferencesKey("drive_fails")
        val driveProblem = stringPreferencesKey("drive_problem")
        val driveCount = intPreferencesKey("drive_count")
        val deviceId = stringPreferencesKey("device_id")
        val weeklyFolder = stringPreferencesKey("weekly_folder")
        val doneDays = stringPreferencesKey("done_days")
    }

    val settings: Flow<Settings> = context.store.data.map { it.toSettings() }

    suspend fun current(): Settings = settings.first()

    private fun Preferences.toSettings() = Settings(
        hour = this[K.hour] ?: 8,
        count = this[K.count] ?: 5,
        reminder = this[K.reminder] ?: true,
        setDay = this[K.setDay] ?: -1,
        passphrase = this[K.passphrase],
        lockBackups = this[K.lock] ?: true,
        driveEmail = this[K.driveEmail],
        driveConnected = this[K.driveConnected] ?: false,
        lastBackupAt = this[K.lastBackup] ?: 0,
        started = this[K.started] ?: false,
        theme = this[K.theme] ?: "system",
        color = this[K.color] ?: "clay",
        driveWeekly = this[K.driveWeekly] ?: false,
        driveLastAt = this[K.driveLastAt] ?: 0,
        driveFails = this[K.driveFails] ?: 0,
        driveProblem = this[K.driveProblem],
        driveCount = this[K.driveCount] ?: 0,
        weeklyFolder = this[K.weeklyFolder],
        doneDays = (this[K.doneDays] ?: "").split(',').mapNotNull { it.toLongOrNull() },
    )

    suspend fun setHour(h: Int) = context.store.edit { it[K.hour] = ((h % 24) + 24) % 24 }
    suspend fun setCount(n: Int) = context.store.edit { it[K.count] = n.coerceIn(1, 20) }
    suspend fun setReminder(on: Boolean) = context.store.edit { it[K.reminder] = on }
    suspend fun setSetDay(d: Long) = context.store.edit { it[K.setDay] = d }
    suspend fun setPassphrase(p: String?) = context.store.edit { if (p.isNullOrEmpty()) it.remove(K.passphrase) else it[K.passphrase] = p }
    suspend fun setLock(on: Boolean) = context.store.edit { it[K.lock] = on }
    suspend fun setDrive(connected: Boolean, email: String?) = context.store.edit {
        it[K.driveConnected] = connected
        if (email != null) it[K.driveEmail] = email else it.remove(K.driveEmail)
    }
    suspend fun setLastBackup(at: Long) = context.store.edit { it[K.lastBackup] = at }
    suspend fun setStarted() = context.store.edit { it[K.started] = true }
    suspend fun setTheme(t: String) = context.store.edit { it[K.theme] = t }
    suspend fun setColor(c: String) = context.store.edit { it[K.color] = c }
    suspend fun setDriveWeekly(on: Boolean) = context.store.edit { it[K.driveWeekly] = on; it[K.driveFails] = 0 }
    suspend fun setDriveSaved(at: Long, count: Int) = context.store.edit {
        it[K.driveLastAt] = at
        it[K.driveCount] = count
        it[K.driveFails] = 0
        it.remove(K.driveProblem)
    }
    suspend fun setDriveProblem(text: String) = context.store.edit { it[K.driveProblem] = text }

    /**
     * This phone's own id on its Drive backups, made the first time it's needed. It says nothing about the phone.
     * The settings stay out of Android's own backup, so a new phone never takes over the old one's id.
     */
    suspend fun deviceId(): String {
        var id = ""
        context.store.edit { id = it[K.deviceId] ?: UUID.randomUUID().toString().also { new -> it[K.deviceId] = new } }
        return id
    }

    /** Counts a missed weekly Drive backup and returns how many in a row. */
    suspend fun addDriveFail(): Int {
        var n = 0
        context.store.edit { n = (it[K.driveFails] ?: 0) + 1; it[K.driveFails] = n }
        return n
    }

    suspend fun clearDrive() = context.store.edit {
        it[K.driveConnected] = false
        it.remove(K.driveEmail)
        it[K.driveWeekly] = false
        it[K.driveFails] = 0
        // The next account you connect starts with no backups.
        it.remove(K.driveLastAt)
        it.remove(K.driveCount)
        it.remove(K.driveProblem)
    }

    suspend fun setWeeklyFolder(uri: String?) = context.store.edit { if (uri == null) it.remove(K.weeklyFolder) else it[K.weeklyFolder] = uri }

    /** Puts back the streak from a backup. */
    suspend fun setDoneDays(days: List<Long>) = context.store.edit { it[K.doneDays] = days.distinct().sorted().takeLast(400).joinToString(",") }

    /** Remembers that you finished the set for this day. Keeps the last 400 days. */
    suspend fun addDoneDay(day: Long) = context.store.edit {
        val days = ((it[K.doneDays] ?: "").split(',').mapNotNull { d -> d.toLongOrNull() } + day).distinct().sorted().takeLast(400)
        it[K.doneDays] = days.joinToString(",")
    }
}
