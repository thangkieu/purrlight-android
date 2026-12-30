package com.thangkieu.purrlight

import android.app.Application
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.thangkieu.purrlight.core.BackupBook
import com.thangkieu.purrlight.core.BackupData
import com.thangkieu.purrlight.core.BackupFormat
import com.thangkieu.purrlight.core.BackupHighlight
import com.thangkieu.purrlight.core.ReviewState
import com.thangkieu.purrlight.core.SafetyCopies
import com.thangkieu.purrlight.data.DriveBackup
import com.thangkieu.purrlight.data.Repository
import com.thangkieu.purrlight.ui.MainViewModel
import com.thangkieu.purrlight.ui.Opened
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The whole way on the emulator: the app's own backup, restore and go back, with a stand-in for Google Drive. */
@RunWith(AndroidJUnit4::class)
class DriveRestoreTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application
    private val repo = Repository.get(app)
    private val vm = MainViewModel(app)

    @Before fun clean() = runBlocking<Unit> {
        FakeDrive.clear()
        repo.dao.deleteAllBooks()
        repo.settingsStore.clearDrive()
        repo.settingsStore.setPassphrase(null)
        repo.settingsStore.setDoneDays(emptyList())
        SafetyCopies(app.filesDir).all().forEach { it.delete() }
    }

    @After fun tidy() = clean()

    private fun library(vararg texts: String) = BackupData(
        1_766_390_400_000,
        listOf(BackupBook("books/a.md", "A", "", 1, texts.map { BackupHighlight(it, "", "", 2, ReviewState(8, 2.65, 2, 99_999, true), null, "g") })),
    )

    private suspend fun texts() = repo.dao.allHighlights().map { it.text }.sorted()

    private suspend fun open(id: String, passphrase: String? = null): BackupData = when (val o = vm.driveOpen(TOKEN, id)) {
        is Opened.Ready -> o.data
        is Opened.Locked -> (vm.open(o.text, passphrase) as Opened.Ready).data
        is Opened.Problem -> throw AssertionError(o.message)
    }

    @Test fun anEmptyPhoneTakesOverAnotherPhonesLockedBackup() = runBlocking<Unit> {
        val theirs = library("One", "Two").copy(doneDays = listOf(20_500, 20_501))
        DriveBackup.upload(TOKEN, theirs, BackupFormat.write(theirs, "purr purr"), true, "other", "Old phone")

        // Connecting an empty phone, or a week passing on it, saves nothing.
        assertNull(vm.driveConnect(TOKEN))
        assertFalse(vm.driveWeeklyIfDue())
        assertEquals(1, FakeDrive.backups.size)
        repo.settingsStore.current().let { assertTrue(it.driveWeekly); assertEquals(0L, it.driveLastAt); assertEquals(0, it.driveFails) }

        val file = vm.driveList(TOKEN).getOrThrow().single()
        assertEquals("Old phone", file.device)
        assertTrue(file.locked && !file.here)
        val data = open(file.id, "purr purr")
        assertEquals(theirs, data)
        assertTrue(vm.restore(data, fromSafetyCopy = false))
        assertEquals(listOf("One", "Two"), texts())
        assertEquals(8, repo.dao.allHighlights().first().interval)
        assertEquals(listOf(20_500L, 20_501L), repo.settingsStore.current().doneDays)

        // This phone's own backups never push out the other phone's.
        repeat(6) { assertNull(vm.driveBackupNow(TOKEN)) }
        val all = vm.driveList(TOKEN).getOrThrow()
        assertEquals(6, all.size)
        assertEquals(5, all.count { it.here })
        assertEquals(5, repo.settingsStore.current().driveCount)
        assertEquals(file.id, all.last().id)
    }

    @Test fun goingBackTwiceUndoesTwoRestores() = runBlocking<Unit> {
        repo.restore(library("Mine"))
        repo.settingsStore.setDoneDays(listOf(20_400))
        assertTrue(vm.restore(library("Wrong one").copy(doneDays = emptyList()), fromSafetyCopy = false))
        assertTrue(repo.settingsStore.current().doneDays.isEmpty())
        // An older backup has no streak in it, so it leaves the one here alone.
        repo.settingsStore.setDoneDays(listOf(20_450))
        assertTrue(vm.restore(library("Another"), fromSafetyCopy = false))
        assertEquals(listOf(20_450L), repo.settingsStore.current().doneDays)

        assertTrue(vm.restore(vm.readSafetyCopy()!!, fromSafetyCopy = true))
        assertEquals(listOf("Wrong one"), texts())
        assertNotNull(vm.readSafetyCopy())
        assertTrue(vm.restore(vm.readSafetyCopy()!!, fromSafetyCopy = true))
        assertEquals(listOf("Mine"), texts())
        assertEquals(listOf(20_400L), repo.settingsStore.current().doneDays)
        assertNull(vm.readSafetyCopy())
    }

    @Test fun aFailedBackupSaysWhyUntilOneGoesThrough() = runBlocking<Unit> {
        repo.restore(library("Mine"))
        FakeDrive.refuse = { if (it == "PUT") 403 to "storageQuotaExceeded" else null }
        val problem = vm.driveBackupNow(TOKEN)!!
        assertTrue(problem, "storage is full" in problem)
        assertEquals(problem, repo.settingsStore.current().driveProblem)
        FakeDrive.refuse = null
        assertNull(vm.driveBackupNow(TOKEN))
        assertNull(repo.settingsStore.current().driveProblem)
        assertEquals("That's no longer in your Drive. Tap Show to look again.", (vm.driveOpen(TOKEN, "gone") as Opened.Problem).message)
    }

    private companion object { const val TOKEN = "token" }
}
