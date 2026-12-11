package com.mynasmah.mykamus.data.recovery

import android.database.sqlite.SQLiteDatabase
import android.os.Build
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
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

/**
 * C1-T24, the MANDATORY GATE of docs/architecture/SPRINT_4_PLAN.md (6.1.9): what the file replacement really does in
 * the app's OWN `databases/` directory, on this Android version. No recovery code may be used until this passes on
 * API 24 and on API 36. It exercises the production [OsFileReplacer] and [OpenDescriptors], and only scratch files
 * named `c1_contract_*`: the dictionary file itself is never touched (checked after every test).
 *
 * Each check logs one line with the tag `C1T24`; those lines are the raw output recorded in the report.
 */
@RunWith(AndroidJUnit4::class)
class C1ReplacementContractInstrumentedTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dictionary = context.getDatabasePath(Constants.DB_NAME)
    private val dir: File = dictionary.parentFile!!
    private val replacer = OsFileReplacer()
    private val prefix = "c1_contract_"

    private var dictionaryBefore = ""

    private fun file(name: String) = File(dir, prefix + name)

    private fun say(check: String, detail: String) = Log.i(TAG, "sdk=${Build.VERSION.SDK_INT} check=$check $detail")

    private fun state(f: File) = if (f.exists()) "${f.length()} bytes, modified ${f.lastModified()}" else "absent"

    private fun sha256(text: String) = MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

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
        dir.listFiles()?.filter { it.name.startsWith(prefix) }?.forEach {
            try {
                Os.chmod(it.path, "755".toInt(8))
            } catch (ignored: Exception) {
            }
            it.deleteRecursively()
        }
    }

    /** A small SQLite file in rollback-journal mode (like the dictionary), closed and with no sidecar left. */
    private fun makeDatabase(f: File, value: String) {
        SQLiteDatabase.openOrCreateDatabase(f.path, null).use { db ->
            db.rawQuery("PRAGMA journal_mode=DELETE", null).use { it.moveToFirst() }
            db.execSQL("CREATE TABLE t(v TEXT)")
            db.execSQL("INSERT INTO t VALUES('$value')")
        }
        for (suffix in listOf("-journal", "-wal", "-shm")) File(f.path + suffix).delete()
    }

    private fun firstValue(db: SQLiteDatabase): String = db.rawQuery("SELECT v FROM t", null).use { if (it.moveToFirst()) it.getString(0) else "<empty>" }

    // ----------------------------------------------------------------------------------------------- the checks

    @Test
    fun checkZeroTheDirectoryIsTheAppsOwnDatabasesDirectory() {
        assertEquals(context.getDatabasePath("anything.db").parentFile!!.canonicalPath, dir.canonicalPath)
        assertTrue("the path names this app", dir.canonicalPath.contains(context.packageName))
        say("0", "PASS dir=${dir.canonicalPath} uid=${Os.getuid()} package=${context.packageName} dictionary=${state(dictionary)}")
    }

    @Test
    fun checkAOsRenameReplacesAnExistingTarget() {
        val target = file("a_target")
        target.writeText("OLD-CONTENT")

        val copy = replacer.writeTemp(ByteArrayInputStream("NEW-CONTENT".toByteArray()), target)
        val temp = copy.temp
        assertEquals(11L, copy.bytes)
        assertEquals(sha256("NEW-CONTENT"), copy.sha256)

        val oldInode = Os.stat(target.path).st_ino
        val tempInode = Os.stat(temp.path).st_ino

        replacer.replace(temp, target)

        assertEquals("NEW-CONTENT", target.readText())
        assertFalse("the temporary file is gone", temp.exists())
        assertEquals("the target is now the file that was the temporary one", tempInode, Os.stat(target.path).st_ino)
        assertNotEquals("and no longer the old one", oldInode, Os.stat(target.path).st_ino)
        say("a", "PASS Os.rename replaced an existing target (new inode $tempInode, old inode $oldInode); writeTemp counted ${copy.bytes} bytes and its SHA-256 matches")
    }

    @Test
    fun checkBAStreamAndAConnectionOpenedBeforeKeepTheOldContent() {
        val target = file("b_target.db")
        val replacement = file("b_new.db")
        makeDatabase(target, "OLD-DB")
        makeDatabase(replacement, "NEW-DB")
        val oldBytes = target.readBytes()

        val stream = FileInputStream(target)
        val before = SQLiteDatabase.openDatabase(target.path, null, SQLiteDatabase.OPEN_READONLY)
        try {
            replacer.replace(replacement, target)

            assertEquals("a connection opened before the replacement still reads the OLD database", "OLD-DB", firstValue(before))
            assertArrayEquals("a stream opened before still reads the old bytes", oldBytes, stream.readBytes())

            SQLiteDatabase.openDatabase(target.path, null, SQLiteDatabase.OPEN_READONLY).use {
                assertEquals("a connection opened after the replacement reads the NEW database", "NEW-DB", firstValue(it))
            }
        } finally {
            before.close()
            stream.close()
        }
        say("b", "PASS a connection and a stream opened before the rename kept the old content; a connection opened after it read the new database")
    }

    @Test
    fun checkCAReadOnlyDirectoryReportsEaccesWithItsErrno() {
        val ro = file("ro")
        ro.mkdirs()
        val target = File(ro, "target")
        val temp = File(ro, "temp")
        target.writeText("OLD-CONTENT")
        temp.writeText("NEW-CONTENT")

        Os.chmod(ro.path, "555".toInt(8))
        try {
            try {
                replacer.replace(temp, target)
                fail("a rename inside a read-only directory must fail")
            } catch (e: ReplaceFailure) {
                assertEquals(FailureCause.PERMISSION, e.reason)
                assertEquals(OsConstants.EACCES, e.errno)
            }
            try {
                replacer.writeTemp(ByteArrayInputStream(ByteArray(8)), File(ro, "new_target"))
                fail("writing a file inside a read-only directory must fail")
            } catch (e: ReplaceFailure) {
                assertEquals("the reason of a failed write is read from the errno too", FailureCause.PERMISSION, e.reason)
                assertEquals(OsConstants.EACCES, e.errno)
            }
            assertEquals("the target is unchanged", "OLD-CONTENT", target.readText())
            assertEquals("the temporary file is unchanged", "NEW-CONTENT", temp.readText())
        } finally {
            Os.chmod(ro.path, "755".toInt(8))
        }
        say("c", "PASS in a read-only directory both the rename and the write failed with PERMISSION and errno EACCES (${OsConstants.EACCES}); nothing was changed")
    }

    @Test
    fun checkDSyncOfTheFileAndOfTheDirectoryWorks() {
        val copy = replacer.writeTemp(ByteArrayInputStream(ByteArray(4096) { 1 }), file("d_target"))   // syncs the file before it returns
        assertEquals(4096L, copy.bytes)
        assertTrue("the directory sync works in the app's own directory", replacer.syncDirectory(dir))
        say("d", "PASS fsync of the file (inside writeTemp) and of the directory worked")
    }

    @Test
    fun checkEOpenDescriptorsShowAConnectionAndReleaseIt() {
        val db = file("e.db")
        makeDatabase(db, "X")
        assertTrue("nothing is open before the connection", OpenDescriptors.pointingAt(listOf(db)).isEmpty())

        val connection = SQLiteDatabase.openDatabase(db.path, null, SQLiteDatabase.OPEN_READONLY)
        val whileOpen = OpenDescriptors.pointingAt(listOf(db)).size
        connection.close()
        val afterClose = OpenDescriptors.pointingAt(listOf(db)).size

        assertTrue("a descriptor on the database is visible while the connection is open", whileOpen >= 1)
        assertEquals("and gone after it is closed", 0, afterClose)
        say("e", "PASS /proc/self/fd links to the database file: while a connection is open=$whileOpen, after close=$afterClose")
    }

    @Test
    fun checkFANonEmptyJournalStaysAfterTheRename() {
        val target = file("f_target")
        val temp = file("f_temp")
        val journal = File(target.path + "-journal")
        target.writeText("OLD")
        temp.writeText("NEW")
        val bytes = ByteArray(512) { 0xAB.toByte() }
        journal.writeBytes(bytes)

        replacer.replace(temp, target)

        assertEquals("NEW", target.readText())
        assertTrue("the old file's journal is still beside the new file: sidecars belong to the path, not to the file", journal.exists())
        assertArrayEquals(bytes, journal.readBytes())
        say("f", "PASS a non-empty -journal (${bytes.size} bytes) was still there after the rename")
    }

    @Test
    fun checkGFilesMoveIsRecorded() {
        val present = try {
            Class.forName("java.nio.file.Files")
            true
        } catch (e: ClassNotFoundException) {
            false
        }
        assertEquals("java.nio.file.Files exists from API 26 on, not before", Build.VERSION.SDK_INT >= 26, present)
        say("g", "PASS java.nio.file.Files available=$present (so Files.move(ATOMIC_MOVE) cannot be the method on API 24)")
    }

    private companion object {
        const val TAG = "C1T24"
    }
}
