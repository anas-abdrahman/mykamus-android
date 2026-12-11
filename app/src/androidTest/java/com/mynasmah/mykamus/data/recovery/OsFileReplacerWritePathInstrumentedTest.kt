package com.mynasmah.mykamus.data.recovery

import android.os.Build
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mynasmah.mykamus.utils.Constants
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileDescriptor
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest

/**
 * The write path of [OsFileReplacer] (Option A of docs/architecture/SPRINT_4_PLAN.md, 6.1.10): `Os.open`, `Os.write`,
 * `Os.fsync` and `Os.close`. A write that takes fewer bytes than asked, and a failure with a given errno, cannot be
 * provoked on a real file system, so the system calls are replaced by fakes that delegate to the real ones. Runs in the
 * app's own `databases/` directory, on scratch files named `c1w_*` only; the dictionary file is never touched.
 *
 * Each check logs one line with the tag `C1W`; those lines are the raw output recorded in the report.
 */
@RunWith(AndroidJUnit4::class)
class OsFileReplacerWritePathInstrumentedTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dictionary = context.getDatabasePath(Constants.DB_NAME)
    private val dir: File = dictionary.parentFile!!
    private val prefix = "c1w_"

    private var dictionaryBefore = ""

    private fun file(name: String) = File(dir, prefix + name)

    private fun say(check: String, detail: String) = Log.i(TAG, "sdk=${Build.VERSION.SDK_INT} check=$check $detail")

    private fun state(f: File) = if (f.exists()) "${f.length()} bytes, modified ${f.lastModified()}" else "absent"

    private fun descriptors(): Int = File("/proc/self/fd").list()?.size ?: -1

    /** What each open descriptor of this process points at (the order of the descriptors does not matter). */
    private fun links(): List<String> = (File("/proc/self/fd").listFiles() ?: emptyArray()).map {
        try {
            Os.readlink(it.path)
        } catch (e: Exception) {
            "?"
        }
    }

    /** The descriptors in [after] that are not in [before], by target: what a failing copy left open. */
    private fun newDescriptors(before: List<String>, after: List<String>): List<String> {
        val extra = after.toMutableList()
        for (b in before) extra.remove(b)
        return extra
    }

    /**
     * No descriptor on a file of THIS test is left open (a deleted temporary file shows as "<path> (deleted)", so a
     * descriptor leaked on a temporary file that was removed is still seen). Descriptors on other files are not the
     * replacer's: the app's own process opens files in this directory at the same time (Firebase's measurement
     * databases, for instance), so they are logged and not counted.
     */
    private fun assertNoNewDescriptors(before: List<String>) {
        val extra = newDescriptors(before, links())
        val ours = extra.filter { it.contains("/$prefix") }
        val others = extra - ours.toSet()
        if (others.isNotEmpty()) Log.i(TAG, "sdk=${Build.VERSION.SDK_INT} note=descriptors opened meanwhile by other code, not counted: $others")
        assertTrue("a descriptor on a file of this test is left open: $ours", ours.isEmpty())
    }

    private fun sha256(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    @Before
    fun prepare() {
        dir.mkdirs()
        cleanup()
        dictionaryBefore = state(dictionary)
    }

    @After
    fun finish() {
        cleanup()
        assertEquals("the dictionary file itself must not be touched", dictionaryBefore, state(dictionary))
    }

    private fun cleanup() {
        dir.listFiles()?.filter { it.name.startsWith(prefix) }?.forEach { it.deleteRecursively() }
    }

    /** Temporary files of the new kind (`<name>.<8 hex>.tmp`) that [name] has left in the directory. */
    private fun temps(name: String): List<File> {
        val pattern = Regex(Regex.escape(prefix + name) + "\\.[0-9a-f]{8}\\.tmp$")
        return dir.listFiles()?.filter { pattern.containsMatchIn(it.name) } ?: emptyList()
    }

    /** An "old database" with non-empty sidecar files, and a way to check that none of it was touched. */
    private inner class OldDatabase(name: String) {
        val files: List<File> = listOf(file(name), File(file(name).path + "-journal"), File(file(name).path + "-wal"), File(file(name).path + "-shm"))
        private val bytes: List<ByteArray>
        private val times: List<Long>

        init {
            files[0].writeBytes(ByteArray(5000) { (it % 251).toByte() })
            files[1].writeBytes(ByteArray(512) { 0xAB.toByte() })
            files[2].writeBytes(ByteArray(64) { 0xCD.toByte() })
            files[3].writeBytes(ByteArray(32) { 0xEF.toByte() })
            bytes = files.map { it.readBytes() }
            times = files.map { it.lastModified() }
        }

        val target: File get() = files[0]

        fun assertUntouched() {
            for ((i, f) in files.withIndex()) {
                assertTrue("${f.name} must still exist", f.exists())
                assertArrayEquals("${f.name} must be byte-identical", bytes[i], f.readBytes())
                assertEquals("${f.name} must keep its modification time", times[i], f.lastModified())
            }
        }
    }

    private fun osWith(onWrite: ((fd: FileDescriptor, buffer: ByteArray, offset: Int, count: Int) -> Int)? = null,
                       onOpen: ((path: String, flags: Int, mode: Int) -> FileDescriptor)? = null,
                       onRename: ((from: String, to: String) -> Unit)? = null): OsOps = object : OsOps by RealOs {
        override fun write(fd: FileDescriptor, buffer: ByteArray, offset: Int, count: Int): Int =
                onWrite?.invoke(fd, buffer, offset, count) ?: RealOs.write(fd, buffer, offset, count)

        override fun open(path: String, flags: Int, mode: Int): FileDescriptor = onOpen?.invoke(path, flags, mode) ?: RealOs.open(path, flags, mode)

        override fun rename(from: String, to: String) {
            if (onRename != null) onRename(from, to) else RealOs.rename(from, to)
        }
    }

    // ------------------------------------------------------------------------------------------------ the checks

    @Test
    fun w1AWriteThatTakesFewerBytesThanAskedIsCompleted() {
        var calls = 0
        val replacer = OsFileReplacer(osWith(onWrite = { fd, buffer, offset, count ->
            calls++
            RealOs.write(fd, buffer, offset, minOf(count, 1000))   // never more than 1000 bytes per call
        }))
        val data = ByteArray(300_000) { (it * 31 + 7).toByte() }

        val copy = replacer.writeTemp(ByteArrayInputStream(data), file("w1_target"))

        assertArrayEquals("every byte reached the file, in order", data, copy.temp.readBytes())
        assertEquals(data.size.toLong(), copy.bytes)
        assertEquals(sha256(data), copy.sha256)
        assertTrue("the writes really were partial ($calls calls for ${data.size} bytes)", calls >= 300)
        say("W1", "PASS ${data.size} bytes written through $calls partial writes of at most 1000 bytes; content and SHA-256 are right")
    }

    @Test
    fun w2AWriteThatReturnsZeroIsAFailureNotAnEndlessLoop() {
        val before = links()
        val replacer = OsFileReplacer(osWith(onWrite = { _, _, _, _ -> 0 }))

        try {
            replacer.writeTemp(ByteArrayInputStream(ByteArray(100) { 1 }), file("w2_target"))
            fail("a write that never takes a byte must fail")
        } catch (e: ReplaceFailure) {
            assertEquals(FailureCause.IO, e.reason)
            assertNull(e.errno)
        }

        assertTrue("no temporary file is left", temps("w2_target").isEmpty())
        assertNoNewDescriptors(before)
        say("W2", "PASS a write returning 0 bytes gave ReplaceFailure(IO) after a bounded number of tries; the temporary file is gone and no descriptor leaked")
    }

    @Test
    fun w3EnospcInTheMiddleOfTheCopyIsStorageFullAndLeavesTheOldDatabaseAlone() {
        val old = OldDatabase("w3_target")
        val before = links()
        var written = 0
        val replacer = OsFileReplacer(osWith(onWrite = { fd, buffer, offset, count ->
            if (written >= 100_000) throw ErrnoException("write", OsConstants.ENOSPC)
            val n = RealOs.write(fd, buffer, offset, count)
            written += n
            n
        }))

        try {
            replacer.writeTemp(ByteArrayInputStream(ByteArray(300_000) { 5 }), old.target)
            fail("the disk fills up: the copy must fail")
        } catch (e: ReplaceFailure) {
            assertEquals(FailureCause.STORAGE_FULL, e.reason)
            assertEquals(OsConstants.ENOSPC, e.errno)
        }

        old.assertUntouched()
        assertTrue("the partial temporary file is deleted", temps("w3_target").isEmpty())
        assertNoNewDescriptors(before)
        say("W3", "PASS ENOSPC after $written bytes: STORAGE_FULL with errno ${OsConstants.ENOSPC}; the old database and its three sidecars are byte-identical with unchanged times; temp deleted; no descriptor leaked")
    }

    @Test
    fun w4EachErrnoIsClassifiedByItsNumberAndNeverByTextAndLeavesNothingBehind() {
        val expected = listOf(
                OsConstants.ENOSPC to FailureCause.STORAGE_FULL,
                OsConstants.EDQUOT to FailureCause.STORAGE_FULL,
                OsConstants.EACCES to FailureCause.PERMISSION,
                OsConstants.EPERM to FailureCause.PERMISSION,
                OsConstants.EROFS to FailureCause.READ_ONLY,
                OsConstants.EIO to FailureCause.IO,
                OsConstants.ENOENT to FailureCause.UNKNOWN
        )
        val before = links()

        for ((errno, cause) in expected) {
            val replacer = OsFileReplacer(osWith(onWrite = { _, _, _, _ -> throw ErrnoException("write", errno) }))
            try {
                replacer.writeTemp(ByteArrayInputStream(ByteArray(10)), file("w4_target"))
                fail("errno $errno must fail the copy")
            } catch (e: ReplaceFailure) {
                assertEquals("errno $errno", cause, e.reason)
                assertEquals(errno, e.errno)
            }
            assertTrue("no temporary file after errno $errno", temps("w4_target").isEmpty())
        }

        assertNoNewDescriptors(before)
        say("W4", "PASS ${expected.size} errnos classified by number: " + expected.joinToString { "${it.first}->${it.second}" })
    }

    @Test
    fun w5AnInterruptedWriteIsRetried() {
        var first = true
        val replacer = OsFileReplacer(osWith(onWrite = { fd, buffer, offset, count ->
            if (first) {
                first = false
                throw ErrnoException("write", OsConstants.EINTR)
            }
            RealOs.write(fd, buffer, offset, count)
        }))
        val data = ByteArray(70_000) { it.toByte() }

        val copy = replacer.writeTemp(ByteArrayInputStream(data), file("w5_target"))

        assertArrayEquals(data, copy.temp.readBytes())
        say("W5", "PASS a write interrupted with EINTR was retried and the copy completed")
    }

    @Test
    fun w6ASourceThatFailsInTheMiddleLeavesTheOldDatabaseAlone() {
        val old = OldDatabase("w6_target")
        val before = links()
        val failing = object : InputStream() {
            var served = 0
            override fun read(): Int = throw UnsupportedOperationException()
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (served >= 100_000) throw IOException("simulated failure of the source")
                val n = minOf(len, 100_000 - served)
                java.util.Arrays.fill(b, off, off + n, 9.toByte())
                served += n
                return n
            }
        }

        try {
            OsFileReplacer().writeTemp(failing, old.target)
            fail("a failing source must fail the copy")
        } catch (e: ReplaceFailure) {
            assertEquals(FailureCause.IO, e.reason)
            assertNull("a source failure has no errno", e.errno)
        }

        old.assertUntouched()
        assertTrue("the partial temporary file is deleted", temps("w6_target").isEmpty())
        assertNoNewDescriptors(before)
        say("W6", "PASS a source failing after 100000 bytes gave ReplaceFailure(IO); the old database and its sidecars are untouched; temp deleted; no descriptor leaked")
    }

    @Test
    fun w7EveryCopyGetsAFreshUniqueTempFileAndAnOldOneIsNeverReused() {
        val leftover = file("w7_target.tmp")                 // what a fixed ".tmp" scheme would have reused
        leftover.writeText("STALE-LEFTOVER")
        val replacer = OsFileReplacer()
        val target = file("w7_target")

        val a = replacer.writeTemp(ByteArrayInputStream("ONE".toByteArray()), target)
        val b = replacer.writeTemp(ByteArrayInputStream("TWO".toByteArray()), target)

        assertNotEquals("two copies never share a temporary file", a.temp.name, b.temp.name)
        assertNotEquals(leftover.name, a.temp.name)
        assertEquals("the old leftover is not touched", "STALE-LEFTOVER", leftover.readText())
        assertEquals("ONE", a.temp.readText())
        assertEquals("TWO", b.temp.readText())
        assertEquals("the temporary file is in the directory of the target", target.absoluteFile.parentFile, a.temp.absoluteFile.parentFile)
        assertTrue("its name is <target>.<8 hex>.tmp", Regex(Regex.escape(target.name) + "\\.[0-9a-f]{8}\\.tmp").matches(a.temp.name))

        // A name that is taken is not reused: another one is tried.
        var opens = 0
        val colliding = OsFileReplacer(osWith(onOpen = { path, flags, mode ->
            if (++opens <= 2) throw ErrnoException("open", OsConstants.EEXIST)
            RealOs.open(path, flags, mode)
        }))
        val c = colliding.writeTemp(ByteArrayInputStream("THREE".toByteArray()), target)
        assertEquals("two names were taken, the third was used", 3, opens)
        assertEquals("THREE", c.temp.readText())

        // And it does not loop for ever when every name is taken.
        var always = 0
        val impossible = OsFileReplacer(osWith(onOpen = { _, _, _ -> always++; throw ErrnoException("open", OsConstants.EEXIST) }))
        try {
            impossible.writeTemp(ByteArrayInputStream("X".toByteArray()), target)
            fail("when every name is taken the copy must fail")
        } catch (e: ReplaceFailure) {
            assertEquals(OsConstants.EEXIST, e.errno)
        }
        assertTrue("a bounded number of name attempts ($always)", always in 1..10)
        say("W7", "PASS fresh unique temp names (<target>.<8 hex>.tmp) in the target's directory; an old '.tmp' was never reused; a taken name was skipped; $always attempts then a clean failure when all were taken")
    }

    @Test
    fun w8ATempFileFromAnotherDirectoryIsRefused() {
        val target = file("w8_target")
        target.writeText("OLD")
        val elsewhere = File(context.cacheDir, "c1w_w8_temp")
        elsewhere.writeText("NEW")
        try {
            try {
                OsFileReplacer().replace(elsewhere, target)
                fail("a temporary file in another directory must be refused")
            } catch (e: IllegalArgumentException) {
                // expected: the rename would not be atomic
            }
            assertEquals("the target is unchanged", "OLD", target.readText())
            assertTrue("the other file is still where it was", elsewhere.exists())
        } finally {
            elsewhere.delete()
        }
        say("W8", "PASS replace() refused a temporary file that is not in the target's directory; nothing was renamed")
    }

    @Test
    fun w9AFailedRenameLeavesTheOldDatabaseAndItsSidecarsUntouched() {
        val errnos = listOf(OsConstants.EACCES, OsConstants.EROFS, OsConstants.ENOSPC, OsConstants.EIO, OsConstants.EXDEV)
        val causes = listOf(FailureCause.PERMISSION, FailureCause.READ_ONLY, FailureCause.STORAGE_FULL, FailureCause.IO, FailureCause.UNKNOWN)

        for ((i, errno) in errnos.withIndex()) {
            val old = OldDatabase("w9_target")
            val replacer = OsFileReplacer(osWith(onRename = { _, _ -> throw ErrnoException("rename", errno) }))
            val copy = replacer.writeTemp(ByteArrayInputStream("NEW".toByteArray()), old.target)

            try {
                replacer.replace(copy.temp, old.target)
                fail("the rename was made to fail with errno $errno")
            } catch (e: ReplaceFailure) {
                assertEquals(causes[i], e.reason)
                assertEquals(errno, e.errno)
            }

            old.assertUntouched()
            assertTrue("the caller still has its temporary file", copy.temp.exists())
            replacer.deleteQuietly(copy.temp)
            assertFalse(copy.temp.exists())
            assertTrue(temps("w9_target").isEmpty())
            cleanup()
        }
        say("W9", "PASS a rename failing with EACCES, EROFS, ENOSPC, EIO and EXDEV left the old database and all three sidecars byte-identical with unchanged times; each was classified by errno")
    }

    private companion object {
        const val TAG = "C1W"
    }
}
