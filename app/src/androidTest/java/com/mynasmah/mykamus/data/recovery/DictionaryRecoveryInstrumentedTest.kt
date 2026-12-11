package com.mynasmah.mykamus.data.recovery

import android.database.sqlite.SQLiteDatabase
import android.os.Build
import android.system.Os
import android.system.OsConstants
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mynasmah.mykamus.data.DatabaseHelper
import com.mynasmah.mykamus.data.LookupResult
import com.mynasmah.mykamus.utils.Constants
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Collections
import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread

/**
 * The recovery core of docs/architecture/SPRINT_4_PLAN.md (6.1.2 to 6.1.8), on the test app's OWN copy of the dictionary.
 * The test names carry the C1-T numbers of 6.1.7. Each check logs one line with the tag `C1R` (the raw output of the report).
 */
@RunWith(AndroidJUnit4::class)
class DictionaryRecoveryInstrumentedTest {

    private val env = RecoveryEnv()

    @Before
    fun prepare() = env.reset()

    @After
    fun finish() {
        env.reset()
        File(env.dir, "c1r_scratch.db").delete()
        File(env.dir, "c1r_scratch.db-journal").delete()
    }

    private fun say(check: String, detail: String) = Log.i("C1R", "sdk=${Build.VERSION.SDK_INT} check=$check $detail")

    private fun assertFound(golden: Map<String, List<Int>>, result: LookupResult) {
        assertTrue("the lookup must find rows, got $result", result is LookupResult.Found)
        assertEquals(golden["${Constants.EN}:water"], (result as LookupResult.Found).items.map { it.id })
    }

    private fun assertNoSidecarsAndNoTemps() {
        for (s in env.sidecars) assertFalse("${s.name} must be gone", s.exists())
        assertTrue("no temporary file may be left: ${env.leftovers().map { it.name }}", env.leftovers().isEmpty())
    }

    /** Damage the dictionary, look a word up with a fresh helper (as a new process would): it must heal once and the results must be the golden list. */
    private fun recoversFrom(check: String, damage: () -> Unit) {
        val golden = env.installHealthy()
        damage()
        val probe = CountingProbe()
        val helper = env.helper(probe)

        assertFound(golden, helper.lookup("water", Constants.EN))

        assertEquals("exactly one replacement", 1, probe.count(RecoveryPoint.AFTER_RENAME))
        env.assertInstalledAndIntact()
        assertNoSidecarsAndNoTemps()
        assertEquals("the golden list is unchanged", golden, env.golden(helper))
        say(check, "PASS recovered once, installed dictionary is the original (SHA-256 ${DictionaryIntegrity.EXPECTED_SHA256.take(16)}...), results equal the golden list")
    }

    // ------------------------------------------------------------------------------------------ missing, damaged

    @Test
    fun t01AMissingDictionaryIsRecoveredFromTheVerifiedAssetWithoutAnError() {
        val golden = env.installHealthy()
        env.db.delete()
        val probe = CountingProbe()
        val helper = env.helper(probe)

        assertFound(golden, helper.lookup("water", Constants.EN))

        assertEquals(1, probe.count(RecoveryPoint.AFTER_RENAME))
        env.assertInstalledAndIntact()
        assertNoSidecarsAndNoTemps()
        say("T01", "PASS a missing dictionary was recovered from the verified asset, no error state, results equal the golden list")
    }

    @Test
    fun t02TheFirstRunCopyIsTheSameRoutineAndItsFailureHasACause() {
        env.reset()
        env.helper().ensureDatabase()
        env.assertInstalledAndIntact()
        val stamp = env.db.lastModified()
        env.helper().ensureDatabase()
        assertEquals("a second call does nothing", stamp, env.db.lastModified())

        env.reset()
        Os.chmod(env.dir.path, "555".toInt(8))
        try {
            env.helper().ensureDatabase()
            fail("the copy cannot work in a directory that cannot be written")
        } catch (e: ReplaceFailure) {
            assertEquals(FailureCause.PERMISSION, e.reason)
            assertEquals(OsConstants.EACCES, e.errno)
        } finally {
            env.restorePermissions()
        }
        assertFalse("nothing pretends the dictionary is there", env.db.exists())
        assertTrue(env.leftovers().isEmpty())
        say("T02", "PASS the first-run copy installed the verified dictionary; in a read-only directory it failed with PERMISSION/EACCES and left nothing")
    }

    @Test
    fun t03TheDictionaryBecameRandomBytes() = recoversFrom("T03") { env.corruptRandom() }

    @Test
    fun t04TheDictionaryWasTruncated() = recoversFrom("T04") { env.corruptTruncated() }

    @Test
    fun t05TheDictionaryHasAGoodHeaderAndGarbagePages() = recoversFrom("T05") { env.corruptGarbagePages() }

    @Test
    fun t06TheDictionaryIsEmpty() = recoversFrom("T06") { env.corruptEmpty() }

    @Test
    fun t07TheDictionaryIsAValidSqliteFileWithoutTheTable() = recoversFrom("T07") { env.corruptNoTable() }

    // ------------------------------------------------------------------------------------ no replacement, with a cause

    @Test
    fun t08AnUnreadableDictionaryIsAPermissionErrorAndNothingIsReplaced() {
        env.installHealthy()
        val before = Snap(listOf(env.db))
        Os.chmod(env.db.path, 0)
        val probe = CountingProbe()
        val result = try {
            env.helper(probe).lookup("water", Constants.EN)
        } finally {
            Os.chmod(env.db.path, "600".toInt(8))
        }

        assertEquals(LookupResult.Failed(FailureKind.PERMISSION), result)
        before.assertUnchanged()
        assertEquals(0, probe.count(RecoveryPoint.AFTER_RENAME))
        assertTrue(env.leftovers().isEmpty())
        say("T08", "PASS a dictionary with no read permission gave Failed(PERMISSION); not replaced, not changed, no temporary file")
    }

    @Test
    fun t09ADamagedDictionaryInADirectoryThatCannotBeWrittenIsReadOnlyAndNothingIsReplaced() {
        env.installHealthy()
        env.corruptRandom()
        val before = Snap(listOf(env.db))
        Os.chmod(env.dir.path, "555".toInt(8))
        val probe = CountingProbe()
        val result = try {
            env.helper(probe).lookup("water", Constants.EN)
        } finally {
            env.restorePermissions()
        }

        assertEquals(LookupResult.Failed(FailureKind.READ_ONLY), result)
        before.assertUnchanged()
        assertEquals(0, probe.count(RecoveryPoint.AFTER_RENAME))
        assertTrue(env.leftovers().isEmpty())
        say("T09", "PASS a damaged dictionary in a directory that cannot be written gave Failed(READ_ONLY); nothing written or deleted")
    }

    @Test
    fun t25ANormalNoResultIsNotAnErrorAndTheAssetInTheApkIsTheOriginal() {
        env.installHealthy()
        val helper = env.helper()
        assertEquals(LookupResult.NotFound, helper.lookup("zzqxjkzzq", Constants.EN))
        assertEquals(DictionaryIntegrity.EXPECTED_SHA256, env.digest(env.context.assets.open(Constants.DB_NAME)))
        say("T25/T27", "PASS an unknown word is NotFound (not Failed); the dictionary asset inside the APK has the SHA-256 of the original")
    }

    // ------------------------------------------------------------------------------------------------ the source

    @Test
    fun t17ASourceThatIsWrongIsRejectedAndNothingChanges() {
        env.installHealthy()
        env.corruptRandom()
        env.plantStaleSidecars()
        val before = Snap(listOf(env.db) + env.sidecars)
        val good = env.context.assets.open(Constants.DB_NAME).readBytes()

        val oneByteDifferent = good.copyOf().also { it[5000] = (it[5000] + 1).toByte() }
        val wrongSize = good.copyOf(1000)

        for ((name, source) in listOf<Pair<String, () -> java.io.InputStream>>(
                "one byte different" to { ByteArrayInputStream(oneByteDifferent) },
                "wrong size" to { ByteArrayInputStream(wrongSize) },
                "cannot be opened" to { throw IOException("asset missing") })) {
            try {
                env.recovery(openAsset = source).install()
                fail("a source that is $name must be rejected")
            } catch (e: SourceRejected) {
                // expected
            }
            before.assertUnchanged()
            assertTrue("no temporary file after '$name'", env.leftovers().isEmpty())
        }

        val result = DatabaseHelper(env.context, env.recovery(openAsset = { ByteArrayInputStream(oneByteDifferent) })).lookup("water", Constants.EN)
        assertEquals(LookupResult.Failed(FailureKind.SOURCE_REJECTED), result)
        before.assertUnchanged()
        say("T17", "PASS a source with one byte different, a wrong size, or that cannot be opened was rejected; the target and its sidecars were untouched; lookup gave Failed(SOURCE_REJECTED)")
    }

    // ----------------------------------------------------------------------- concurrency, guard, descriptors

    @Test
    fun t19EightLookupsThatFailTogetherShareOneRecovery() {
        val golden = env.installHealthy()
        env.corruptRandom()
        val probe = CountingProbe()
        val helper = env.helper(probe)
        val start = CountDownLatch(1)
        val results = Collections.synchronizedList(mutableListOf<LookupResult>())

        val workers = (1..8).map { thread { start.await(); results.add(helper.lookup("water", Constants.EN)) } }
        start.countDown()
        workers.forEach { it.join(120_000) }

        assertEquals(8, results.size)
        for (r in results) assertFound(golden, r)
        assertEquals("one copy, one verification, one rename", 1, probe.count(RecoveryPoint.AFTER_VERIFY))
        assertEquals(1, probe.count(RecoveryPoint.AFTER_RENAME))

        // a lookup after the recovery does not recover again
        assertFound(golden, helper.lookup("water", Constants.EN))
        assertEquals(1, probe.count(RecoveryPoint.AFTER_RENAME))
        env.assertInstalledAndIntact()
        assertNoSidecarsAndNoTemps()
        say("T19/T22", "PASS 8 simultaneous lookups on a damaged dictionary caused exactly 1 replacement; all 8 got the golden results; a later lookup did not recover again")
    }

    @Test
    fun t21ARecoveryThatDoesNotFixTheProblemIsTriedOncePerIncidentAndThenStops() {
        env.installHealthy()
        env.corruptRandom()
        val probe = CountingProbe()
        val doesNothing = object : FileReplacer by OsFileReplacer() {
            override fun replace(temp: File, target: File) {
                // the rename "succeeds" but nothing changes: the dictionary stays damaged
            }
        }
        val helper = DatabaseHelper(env.context, env.recovery(replacer = doesNothing, probe = probe))

        val first = helper.lookup("water", Constants.EN)

        assertEquals(LookupResult.Failed(FailureKind.DAMAGED_UNRECOVERED), first)
        assertEquals("one automatic replacement for the incident, no loop", 1, probe.count(RecoveryPoint.AFTER_RENAME))

        helper.lookup("water", Constants.EN)   // the user's Retry: a new incident
        assertEquals("a new incident may try once more", 2, probe.count(RecoveryPoint.AFTER_RENAME))
        say("T21", "PASS a recovery that fixed nothing was tried once, then Failed(DAMAGED_UNRECOVERED); a new search (the user's Retry) tried once more")
    }

    @Test
    fun t23AReplacementIsRefusedWhileADescriptorIsOpenOnTheDictionary() {
        env.installHealthy()
        val before = Snap(listOf(env.db) + env.sidecars)
        val held = SQLiteDatabase.openDatabase(env.db.path, null, SQLiteDatabase.OPEN_READONLY)
        try {
            try {
                env.recovery().install()
                fail("a replacement must be refused while a connection is open on the dictionary")
            } catch (e: HandleStillOpen) {
                assertTrue(e.files.any { it.name == env.db.name })
            }
            before.assertUnchanged()
            assertTrue("the refused attempt left no temporary file", env.leftovers().isEmpty())
        } finally {
            held.close()
        }
        env.recovery().install()
        env.assertInstalledAndIntact()
        say("T23", "PASS with a connection open on the dictionary the replacement was refused (HandleStillOpen) and nothing changed; with it closed the replacement worked")
    }

    @Test
    fun t23bARecoveryClosesItsSharedConnectionBeforeTheReplacement() {
        val golden = env.installHealthy()
        val probe = CountingProbe()
        val helper = env.helper(probe)
        assertTrue(helper.lookup("water", Constants.EN) is LookupResult.Found)   // the shared connection is open on the file now

        FileOutputStream(env.db, false).use { it.write(ByteArray(8192) { 9 }) }   // the same file, damaged in place

        val result = helper.lookup("book", Constants.EN)

        assertTrue("it recovered although a connection was open: $result", result is LookupResult.Found)
        assertEquals(golden["${Constants.EN}:book"], (result as LookupResult.Found).items.map { it.id })
        assertEquals(1, probe.count(RecoveryPoint.AFTER_RENAME))
        env.assertInstalledAndIntact()
        say("T23b", "PASS the shared connection was open on the file when it was damaged in place; the recovery closed it first and replaced the file")
    }

    // ---------------------------------------------------------------------------------------------- sidecars

    @Test
    fun t28AFailedRenameLeavesTheDamagedDatabaseAndAllSidecarsUntouched() {
        env.installHealthy()
        env.corruptRandom()
        env.plantStaleSidecars()
        val before = Snap(listOf(env.db) + env.sidecars)
        val failing = object : FileReplacer by OsFileReplacer() {
            override fun replace(temp: File, target: File) = throw ReplaceFailure(FailureCause.PERMISSION, OsConstants.EACCES, "simulated rename failure")
        }

        try {
            env.recovery(replacer = failing).install()
            fail("the rename was made to fail")
        } catch (e: ReplaceFailure) {
            assertEquals(FailureCause.PERMISSION, e.reason)
        }
        before.assertUnchanged()
        assertTrue("the temporary file is deleted", env.leftovers().isEmpty())

        val result = DatabaseHelper(env.context, env.recovery(replacer = failing)).lookup("water", Constants.EN)
        assertEquals(LookupResult.Failed(FailureKind.PERMISSION), result)
        before.assertUnchanged()
        say("T28", "PASS a failed rename left the damaged database and all three non-empty sidecars byte-identical with unchanged modification times; temp deleted; lookup gave Failed(PERMISSION)")
    }

    @Test
    fun t29ASuccessfulRecoveryDeletesTheStaleSidecarsAfterTheRename() {
        val golden = env.installHealthy()
        env.corruptRandom()
        env.plantStaleSidecars()
        val probe = CountingProbe {point, _ ->
            if (point == RecoveryPoint.AFTER_VERIFY) assertTrue("before the rename every sidecar is still there", env.sidecars.all { it.exists() })
        }
        val helper = env.helper(probe)

        assertFound(golden, helper.lookup("water", Constants.EN))

        assertEquals(1, probe.count(RecoveryPoint.AFTER_RENAME))
        assertNoSidecarsAndNoTemps()
        env.assertInstalledAndIntact()
        say("T29", "PASS the three stale sidecars were still present at AFTER_VERIFY and were deleted after the rename")
    }

    /** A real rollback journal: the one SQLite writes while a transaction is open on a small scratch database. */
    private fun realJournalBytes(): ByteArray {
        val scratch = File(env.dir, "c1r_scratch.db")
        scratch.delete()
        File(scratch.path + "-journal").delete()
        var bytes = ByteArray(0)
        SQLiteDatabase.openOrCreateDatabase(scratch.path, null).use { db ->
            db.rawQuery("PRAGMA journal_mode=DELETE", null).use { it.moveToFirst() }
            db.execSQL("CREATE TABLE t(v TEXT)")
            for (i in 0 until 200) db.execSQL("INSERT INTO t VALUES('row $i ----------------------------------------------')")
            db.beginTransaction()
            try {
                db.execSQL("UPDATE t SET v='changed'")
                bytes = File(scratch.path + "-journal").readBytes()
            } finally {
                db.endTransaction()
            }
        }
        scratch.delete()
        File(scratch.path + "-journal").delete()
        return bytes
    }

    @Test
    fun t30AHealthyDictionaryWithAStaleJournalStillAnswersAndIsNeverReplaced() {
        val real = realJournalBytes()
        assertTrue("a real rollback journal was captured (${real.size} bytes)", real.size > 512)

        for ((name, journal) in listOf("a real hot journal of another database" to real, "random bytes" to ByteArray(512) { 0xAB.toByte() })) {
            val golden = env.installHealthy()
            env.sidecars[0].writeBytes(journal)
            val probe = CountingProbe()

            assertFound(golden, env.helper(probe).lookup("water", Constants.EN))

            env.assertInstalledAndIntact()
            assertEquals("a healthy dictionary is never replaced because of a sidecar", 0, probe.count(RecoveryPoint.AFTER_RENAME))
            say("T30", "PASS ($name, ${journal.size} bytes) lookup answered and the dictionary was not replaced; the journal is ${if (env.sidecars[0].exists()) "still there (SQLite tolerated it)" else "gone (the lookup failed first, the diagnosis deleted it)"}")
        }
    }

    @Test
    fun t31AZeroLengthJournalIsHarmless() {
        val golden = env.installHealthy()
        env.sidecars[0].writeBytes(ByteArray(0))
        val probe = CountingProbe()

        assertFound(golden, env.helper(probe).lookup("water", Constants.EN))

        assertEquals(0, probe.count(RecoveryPoint.AFTER_RENAME))
        env.assertInstalledAndIntact()
        say("T31", "PASS a zero-length -journal next to a healthy dictionary: the lookup answered, no replacement")
    }

    /** A dictionary with a good first page and a damaged body, and a stale journal: the diagnosis must say STALE_SIDECARS. */
    private fun staleJournalWithAFailingBody() {
        env.corruptGarbagePages()
        env.sidecars[0].writeBytes(ByteArray(512) { 0xAB.toByte() })
    }

    @Test
    fun t32AStaleSidecarThatCannotBeDeletedIsAnErrorWithItsCauseAndNothingElseChanges() {
        env.installHealthy()
        staleJournalWithAFailingBody()
        val before = Snap(listOf(env.db) + env.sidecars)
        val cannotDelete: (File) -> Unit = { throw ReplaceFailure(FailureCause.PERMISSION, OsConstants.EACCES, "simulated") }
        val probe = CountingProbe()

        val result = DatabaseHelper(env.context, env.recovery(remove = cannotDelete, probe = probe)).lookup("water", Constants.EN)

        assertEquals(LookupResult.Failed(FailureKind.PERMISSION), result)
        before.assertUnchanged()
        assertEquals("a cleanup that failed is not followed by a replacement", 0, probe.count(RecoveryPoint.AFTER_RENAME))
        say("T32", "PASS a stale sidecar that could not be deleted gave Failed(PERMISSION); the database and the sidecar were untouched; no replacement")
    }

    @Test
    fun t32bAfterTheCleanupASecondDiagnosisThatSaysDamagedContinuesWithTheRecovery() {
        val golden = env.installHealthy()
        staleJournalWithAFailingBody()
        val probe = CountingProbe()

        assertFound(golden, env.helper(probe).lookup("water", Constants.EN))

        assertEquals("the cleanup did not use up the one replacement", 1, probe.count(RecoveryPoint.AFTER_RENAME))
        assertNoSidecarsAndNoTemps()
        env.assertInstalledAndIntact()
        say("T32b", "PASS stale journal + damaged body: sidecar cleanup first (not a replacement), the second diagnosis said DAMAGED, then exactly one replacement")
    }

    // -------------------------------------------------------------------------------- leftovers and crash states

    @Test
    fun t33to36AfterEachCrashPointTheNextProcessEndsWithAWorkingDictionary() {
        val golden = env.installHealthy()
        val asset = env.context.assets.open(Constants.DB_NAME).readBytes()

        // Point 1: a damaged dictionary and the partial temporary file a death during the copy leaves.
        env.corruptRandom()
        File(env.dir, env.db.name + ".deadbeef.tmp").writeBytes(asset.copyOf(1_048_576))
        var probe = CountingProbe()
        assertFound(golden, env.helper(probe).lookup("water", Constants.EN))
        assertEquals(1, probe.count(RecoveryPoint.AFTER_RENAME))
        env.assertInstalledAndIntact()
        assertNoSidecarsAndNoTemps()
        say("T33", "PASS point 1 (partial temp + damaged dictionary): the next process recovered, the partial temp is gone and was never installed")

        // Point 2: a damaged dictionary and a COMPLETE temporary file (a death after the verification, before the rename).
        env.closeHelpers()   // a new process: the dead one's connections are gone
        env.corruptRandom()
        File(env.dir, env.db.name + ".cafef00d.tmp").writeBytes(asset)
        probe = CountingProbe()
        assertFound(golden, env.helper(probe).lookup("water", Constants.EN))
        assertEquals(1, probe.count(RecoveryPoint.AFTER_RENAME))
        env.assertInstalledAndIntact()
        assertNoSidecarsAndNoTemps()
        say("T34", "PASS point 2 (complete leftover temp + damaged dictionary): the leftover was deleted and a fresh verified copy installed")

        // Point 5 as a power loss: the old, damaged file is back over the new one.
        env.closeHelpers()
        env.corruptRandom()
        probe = CountingProbe()
        assertFound(golden, env.helper(probe).lookup("water", Constants.EN))
        assertEquals("the recovery is idempotent", 1, probe.count(RecoveryPoint.AFTER_RENAME))
        env.assertInstalledAndIntact()
        say("T36", "PASS the rename undone by a power loss: the damaged file was recovered again")

        // Point 4: the new dictionary is in place, the stale non-empty sidecars are still there.
        env.closeHelpers()
        env.plantStaleSidecars()
        probe = CountingProbe()
        assertFound(golden, env.helper(probe).lookup("water", Constants.EN))
        assertEquals("no second replacement", 0, probe.count(RecoveryPoint.AFTER_RENAME))
        assertNoSidecarsAndNoTemps()
        env.assertInstalledAndIntact()
        say("T35", "PASS point 4 (new dictionary + stale sidecars): lookups work, the sidecars are gone, no second replacement")
    }

    @Test
    fun t38ALeftoverTemporaryFileIsNeverInstalledWhateverItContains() {
        val golden = env.installHealthy()
        val asset = env.context.assets.open(Constants.DB_NAME).readBytes()
        env.corruptRandom()

        // 1. a valid SQLite dictionary with the wrong content: if it were installed the results would differ
        val wrong = File(env.dir, env.db.name + ".0badc0de.tmp")
        SQLiteDatabase.openOrCreateDatabase(wrong.path, null).use {
            it.execSQL("CREATE TABLE kamus(id INTEGER, arab_cari TEXT, arab_ori TEXT, arab_des TEXT, melayu TEXT, english TEXT)")
            it.execSQL("INSERT INTO kamus VALUES(1, 'x', 'x', 'x', 'x', 'water-impostor')")
        }
        // 2. a complete, correct copy (it too is deleted and replaced by a freshly verified one)
        File(env.dir, env.db.name + ".1234abcd.tmp").writeBytes(asset)
        // 3. a partial file
        File(env.dir, env.db.name + ".feedface.tmp").writeBytes(ByteArray(300_000) { 3 })
        val leftoverNames = env.leftovers().map { it.name }
        assertEquals(3, leftoverNames.size)

        val probe = CountingProbe()
        assertFound(golden, env.helper(probe).lookup("water", Constants.EN))

        assertEquals(golden, env.golden(env.helper()))
        env.assertInstalledAndIntact()
        assertNoSidecarsAndNoTemps()
        for (name in leftoverNames) assertFalse("the leftover $name must be gone", File(env.dir, name).exists())
        assertTrue("a fresh copy was written from the asset (the leftovers were not installed)", probe.count(RecoveryPoint.DURING_COPY) > 0)
        assertEquals("and verified once", 1, probe.count(RecoveryPoint.AFTER_VERIFY))
        say("T38", "PASS 3 leftover temporary files (wrong content, complete copy, partial) were deleted at the start of the recovery and none was installed; the installed dictionary has the SHA-256 of the original")
    }
}
