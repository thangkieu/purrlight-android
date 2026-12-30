package com.thangkieu.purrlight

import com.thangkieu.purrlight.core.BackupBook
import com.thangkieu.purrlight.core.BackupData
import com.thangkieu.purrlight.core.BackupFormat
import com.thangkieu.purrlight.core.BackupHighlight
import com.thangkieu.purrlight.core.ReviewState
import com.thangkieu.purrlight.data.DriveBackup
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Three pretend phones sharing one stand-in for Google Drive. */
class DriveBackupTest {
    private class Phone(val id: String, val name: String) {
        suspend fun backUp(highlights: Int, passphrase: String? = null): Int {
            val data = library(highlights)
            return DriveBackup.upload("token", data, BackupFormat.write(data, passphrase), passphrase != null, id, name)
        }
        suspend fun list() = DriveBackup.list("token", id)
    }

    private val pixel = Phone("a", "Thang’s Pixel")
    private val tablet = Phone("b", "Tablet")
    private val fresh = Phone("c", "New phone")

    @Before fun clean() = FakeDrive.clear()

    @Test fun eachPhoneKeepsItsOwnLastFive() = runBlocking<Unit> {
        repeat(7) { pixel.backUp(10 + it) }
        repeat(6) { tablet.backUp(20 + it) }
        assertEquals(1, fresh.backUp(1))

        val seen = tablet.list()
        assertEquals(listOf(1, 25, 24, 23, 22, 21, 16, 15, 14, 13, 12), seen.map { it.highlights })
        assertEquals(5, seen.count { it.here })
        assertEquals(setOf("Tablet"), seen.filter { it.here }.map { it.device }.toSet())
        assertEquals(setOf("Thang’s Pixel", "New phone"), seen.filter { !it.here }.map { it.device }.toSet())
        assertEquals(5, tablet.backUp(26))
    }

    @Test fun backupsFromBeforeTheLabelStayAndStillOpen() = runBlocking<Unit> {
        pixel.backUp(3, "purr purr")
        FakeDrive.backups.single().meta.getJSONObject("appProperties").apply { remove("device"); remove("deviceName") }
        repeat(6) { pixel.backUp(4) }
        val old = pixel.list().last()
        assertEquals(6, pixel.list().size)
        assertNull(old.device)
        assertFalse(old.here)
        assertTrue(old.locked)
        assertEquals(library(3), BackupFormat.read(DriveBackup.read("token", old.id), "purr purr"))
    }

    @Test fun theNewOneIsInDriveBeforeAnOldOneGoes() = runBlocking<Unit> {
        repeat(5) { pixel.backUp(it + 1) }
        FakeDrive.asked.clear()
        pixel.backUp(6)
        assertTrue(FakeDrive.asked.indexOf("PUT") < FakeDrive.asked.indexOf("DELETE"))

        // An upload that fails takes nothing away.
        val before = pixel.list()
        FakeDrive.refuse = { if (it == "PUT") 403 to "storageQuotaExceeded" else null }
        val e = runCatching { pixel.backUp(7) }.exceptionOrNull()!!
        assertTrue(DriveBackup.problem(e), "storage is full" in DriveBackup.problem(e))
        FakeDrive.refuse = null
        assertEquals(before, pixel.list())

        // One that is saved counts, even if tidying up fails.
        FakeDrive.refuse = { if (it == "DELETE") 500 to "backendError" else null }
        assertEquals(5, pixel.backUp(8))
        FakeDrive.refuse = null
        assertEquals(6, pixel.list().size)
    }

    @Test fun problemsSayWhatToDo() = runBlocking<Unit> {
        fun problem(work: suspend () -> Unit) = runBlocking { DriveBackup.problem(runCatching { work() }.exceptionOrNull()!!) }
        FakeDrive.offline = true
        assertTrue("connection" in problem { pixel.list() })
        FakeDrive.offline = false
        FakeDrive.refuse = { 403 to "userRateLimitExceeded" }
        assertTrue("busy" in problem { pixel.list() })
        FakeDrive.refuse = { 401 to "authError" }
        assertTrue("Connect again" in problem { pixel.list() })
        FakeDrive.refuse = null
        assertTrue("no longer in your Drive" in problem { DriveBackup.read("token", "gone") })
    }

    @Test fun aLongPhoneNameFitsInItsLabel() {
        assertEquals("Thang's phone", DriveBackup.labelFor("Thang's phone"))
        assertEquals("\uD83D\uDC31".repeat(25), DriveBackup.labelFor("\uD83D\uDC31".repeat(60)))
    }

    private companion object {
        fun library(n: Int) = BackupData(
            1_766_390_400_000,
            listOf(BackupBook("books/a.md", "A", "", 1, List(n) { BackupHighlight("Highlight $it", "", "", 2, ReviewState(), null, null) })),
            listOf(20_500),
        )
    }
}
