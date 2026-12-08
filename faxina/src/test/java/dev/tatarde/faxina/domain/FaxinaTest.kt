package dev.tatarde.faxina.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files
import kotlin.random.Random

class FaxinaTest {
    @get:Rule val tmp = TemporaryFolder()

    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun file(rel: String, bytes: ByteArray, ageDays: Int = 0): File =
        File(tmp.root, rel).apply {
            parentFile!!.mkdirs()
            writeBytes(bytes)
            setLastModified(now - ageDays * day)
        }

    private fun rnd(size: Int, seed: Int) = Random(seed).nextBytes(size)

    private fun roots() = listOf(
        ScanRoot(File(tmp.root, "Download"), Root.DOWNLOAD),
        ScanRoot(File(tmp.root, "WhatsApp/Media"), Root.WHATSAPP),
    )

    @Test
    fun scanSkipsDatabasesBackupsHiddenAndNomedia() {
        file("WhatsApp/Media/WhatsApp Images/a.jpg", rnd(10, 1))
        file("WhatsApp/Media/.Statuses/s.jpg", rnd(10, 2))
        file("WhatsApp/Media/.hidden/x.jpg", rnd(10, 3))
        file("WhatsApp/Media/Databases/msgstore.db", rnd(10, 4))
        file("WhatsApp/Media/Backups/b.crypt", rnd(10, 5))
        file("WhatsApp/Media/WhatsApp Images/.nomedia", rnd(10, 6))
        file("Download/app.apk", rnd(10, 7))
        val names = Scanner.scan(roots()).map { it.name }.toSet()
        assertEquals(setOf("a.jpg", "s.jpg", "app.apk"), names)
    }

    @Test
    fun scanDoesNotFollowSymlinks() {
        val outside = file("Outside/secret.jpg", rnd(10, 1))
        File(tmp.root, "Download").mkdirs()
        Files.createSymbolicLink(File(tmp.root, "Download/link").toPath(), outside.parentFile!!.toPath())
        assertTrue(Scanner.scan(roots()).isEmpty())
    }

    @Test
    fun duplicatesKeepOneCopyPreferringNotSentThenOldest() {
        val data = rnd(200 * 1024, 9)
        file("WhatsApp/Media/WhatsApp Images/Sent/a.jpg", data, ageDays = 30)
        file("WhatsApp/Media/WhatsApp Images/b.jpg", data, ageDays = 10)
        file("WhatsApp/Media/WhatsApp Images/c.jpg", data, ageDays = 5)
        file("Download/c-other.jpg", rnd(200 * 1024, 10)) // same size, different content
        val groups = Duplicates.find(Scanner.scan(roots()))
        assertEquals(1, groups.size)
        assertEquals("b.jpg", groups[0].keep.name)
        assertEquals(setOf("a.jpg", "c.jpg"), groups[0].extras.map { it.name }.toSet())
    }

    @Test
    fun sameEdgesDifferentMiddleAreNotDuplicates() {
        val a = rnd(300 * 1024, 1)
        val b = a.copyOf().also { it[150 * 1024] = (it[150 * 1024] + 1).toByte() }
        file("Download/a.bin", a)
        file("Download/b.bin", b)
        assertTrue(Duplicates.find(Scanner.scan(roots())).isEmpty())
    }

    @Test
    fun smallFilesIgnoredForDuplicates() {
        val data = rnd(10 * 1024, 3)
        file("Download/a.txt", data)
        file("Download/b.txt", data)
        assertTrue(Duplicates.find(Scanner.scan(roots())).isEmpty())
    }

    @Test
    fun categoriesFollowRules() {
        file("WhatsApp/Media/.Statuses/s.mp4", rnd(100, 1))
        file("Download/x.apk", rnd(100, 2))
        file("Download/x.zip", rnd(100, 3), ageDays = 61)
        file("WhatsApp/Media/WhatsApp Video/big.mp4", rnd(17 * 1024 * 1024, 4))
        file("WhatsApp/Media/WhatsApp Video/small.mp4", rnd(100, 5))
        file("WhatsApp/Media/WhatsApp Images/Sent/me.jpg", rnd(100, 6))
        file("WhatsApp/Media/WhatsApp Documents/old.pdf", rnd(100, 7), ageDays = 91)
        file("WhatsApp/Media/WhatsApp Voice Notes/202401/v.opus", rnd(100, 8), ageDays = 61)
        file("WhatsApp/Media/WhatsApp Voice Notes/202412/new.opus", rnd(100, 9), ageDays = 1)

        val files = Scanner.scan(roots())
        val r = Categorizer.categorize(files, Duplicates.find(files), now).associate { it.category to it.files.map { f -> f.name }.toSet() }

        assertEquals(setOf("s.mp4"), r[Category.STATUSES])
        assertEquals(setOf("x.apk"), r[Category.INSTALLERS])
        assertEquals(setOf("x.zip"), r[Category.ARCHIVES])
        assertEquals(setOf("x.zip"), r[Category.OLD_DOWNLOADS])
        assertEquals(setOf("big.mp4"), r[Category.BIG_VIDEOS])
        assertEquals(setOf("me.jpg"), r[Category.SENT])
        assertEquals(setOf("old.pdf"), r[Category.OLD_WHATSAPP])
        assertEquals(setOf("v.opus"), r[Category.OLD_VOICE])
        assertFalse(Category.DUPLICATES in r)
    }

    @Test
    fun reclaimableCountsEachFileOnce() {
        file("Download/x.zip", rnd(1000, 3), ageDays = 61) // archive + old download
        val files = Scanner.scan(roots())
        val res = Categorizer.categorize(files, emptyList(), now)
        assertEquals(2, res.size)
        assertEquals(1000L, Categorizer.reclaimable(res))
    }

    @Test
    fun scopeGuardBlocksOutsideAndProtectedPaths() {
        val ok = file("Download/a.jpg", rnd(10, 1))
        val outside = file("DCIM/Camera/photo.jpg", rnd(10, 2))
        val db = file("WhatsApp/Media/Databases/msgstore.db", rnd(10, 3))
        val rootDirs = roots().map { it.dir }
        assertTrue(ScopeGuard.isAllowed(ok.path, rootDirs))
        assertFalse(ScopeGuard.isAllowed(outside.path, rootDirs))
        assertFalse(ScopeGuard.isAllowed(db.path, rootDirs))
        assertFalse(ScopeGuard.isAllowed(File(tmp.root, "Download/../DCIM/Camera/photo.jpg").path, rootDirs))
        assertFalse(ScopeGuard.isAllowed(File(tmp.root, "Download").path, rootDirs))
    }

    @Test
    fun deleterOnlyDeletesInsideScopeAndReportsFreed() {
        val a = file("Download/a.jpg", rnd(1234, 1))
        val cam = file("DCIM/Camera/photo.jpg", rnd(10, 2))
        val r = Deleter.delete(listOf(a.path, cam.path), roots().map { it.dir })
        assertEquals(listOf(a.path), r.deleted)
        assertEquals(1234L, r.freed)
        assertEquals(listOf(cam.path), r.failed)
        assertFalse(a.exists())
        assertTrue(cam.exists())
    }
}
