package com.mynasmah.mykamus.data.recovery

import com.mynasmah.mykamus.data.installTestPack
import com.mynasmah.mykamus.data.testDictionary
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.system.Os
import androidx.test.platform.app.InstrumentationRegistry
import com.mynasmah.mykamus.data.DatabaseHelper
import com.mynasmah.mykamus.utils.Constants
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.Optional
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/** A recovery probe that counts how often each point was reached, and can run code at a point. */
internal class CountingProbe(private val onReach: (RecoveryPoint, Long) -> Unit = { _, _ -> }) : RecoveryProbe {
    private val counts = ConcurrentHashMap<RecoveryPoint, AtomicInteger>()
    override fun reached(point: RecoveryPoint, detail: Long) {
        counts.getOrPut(point) { AtomicInteger() }.incrementAndGet()
        onReach(point, detail)
    }

    fun count(point: RecoveryPoint): Int = counts[point]?.get() ?: 0
}

/** Files and what is needed to check that none of them was touched (bytes and modification time). */
internal class Snap(val files: List<File>) {
    private val bytes = files.map { if (it.exists()) it.readBytes() else null }
    private val times = files.map { if (it.exists()) it.lastModified() else -1L }

    fun assertUnchanged() {
        for ((i, f) in files.withIndex()) {
            val before = bytes[i]
            if (before == null) {
                assertTrue("${f.name} must still not exist", !f.exists())
            } else {
                assertTrue("${f.name} must still exist", f.exists())
                assertArrayEquals("${f.name} must be byte-identical", before, f.readBytes())
                assertEquals("${f.name} must keep its modification time", times[i], f.lastModified())
            }
        }
    }
}

/**
 * The test app's OWN copy of the dictionary, in its own `databases/` directory, and the ways to damage it. The dictionary
 * in the repository and the asset in the APK are only read.
 */
internal class RecoveryEnv {

    val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    val db: File = context.getDatabasePath(Constants.DB_NAME)
    val dir: File = db.parentFile!!
    val sidecars: List<File> = DictionaryRecovery.SIDECAR_SUFFIXES.map { File(db.path + it) }

    private val dirMode = Os.stat(dir.path).st_mode and "7777".toInt(8)

    /** Words whose results are the golden list: the same ids, in the same order, before and after any recovery. */
    val queries = listOf(Constants.EN to "water", Constants.EN to "book", Constants.MY to "air", Constants.AR to "كتاب")

    /** Every helper the kit made: closed at the next reset, so that no connection outlives its test. */
    private val helpers = mutableListOf<DatabaseHelper>()

    /** What the death of a process does to its connections: every one is closed, the files stay. */
    fun closeHelpers() {
        helpers.forEach { it.close() }
        helpers.clear()
    }

    fun reset() {
        closeHelpers()
        restorePermissions()
        (listOf(db) + sidecars + leftovers()).forEach { it.delete() }
        installTestPack(context)
    }

    fun restorePermissions() {
        try {
            Os.chmod(dir.path, dirMode)
        } catch (ignored: Exception) {
        }
        try {
            if (db.exists()) Os.chmod(db.path, "600".toInt(8))
        } catch (ignored: Exception) {
        }
    }

    fun leftovers(): List<File> {
        val pattern = Regex(Regex.escape(db.name) + "\\.[0-9a-f]{8}\\.tmp$")
        return dir.listFiles()?.filter { pattern.containsMatchIn(it.name) } ?: emptyList()
    }

    fun helper(probe: RecoveryProbe? = null): DatabaseHelper = DatabaseHelper(context, Optional.ofNullable(probe)).also { helpers.add(it) }

    /** A healthy dictionary in place (through the app's first-run routine), and the golden list read from it. */
    fun installHealthy(): Map<String, List<Int>> {
        reset()
        DatabaseHelper(context).ensureDatabase()
        val reader = helper()
        try {
            return golden(reader)
        } finally {
            reader.close()   // the golden list must not leave a connection on the file the test is about to damage
        }
    }

    fun golden(helper: DatabaseHelper): Map<String, List<Int>> =
            queries.associate { (language, word) -> "$language:$word" to helper.getKamusData(word, language).map { it.id } }

    fun sha256(file: File): String = digest(file.inputStream())

    fun digest(stream: InputStream): String {
        val d = MessageDigest.getInstance("SHA-256")
        stream.use {
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = it.read(buffer)
                if (n < 0) break
                d.update(buffer, 0, n)
            }
        }
        return d.digest().joinToString("") { "%02x".format(it) }
    }

    fun assertInstalledAndIntact() {
        assertEquals("the installed dictionary is the original, byte for byte", DictionaryIntegrity.EXPECTED_SHA256, sha256(db))
        assertEquals(DictionaryIntegrity.EXPECTED_BYTES, db.length())
    }

    // ----------------------------------------------------------------------------------------------- damage

    fun corruptRandom() = db.writeBytes(ByteArray(8192) { (it * 131 + 17).toByte() })

    fun corruptTruncated() = db.writeBytes(db.readBytes().copyOf(64 * 1024))

    /** A good header page, then garbage. */
    fun corruptGarbagePages() {
        val good = db.readBytes().copyOf(4096)
        db.writeBytes(good + ByteArray(200_000) { (it * 7 + 3).toByte() })
    }

    fun corruptEmpty() = db.writeBytes(ByteArray(0))

    /** A valid SQLite file that has no table `kamus`. */
    fun corruptNoTable() {
        db.delete()
        SQLiteDatabase.openOrCreateDatabase(db.path, null).use { it.execSQL("CREATE TABLE other(x INTEGER)") }
        for (s in sidecars) s.delete()
    }

    fun plantStaleSidecars() {
        sidecars[0].writeBytes(ByteArray(512) { 0xAB.toByte() })
        sidecars[1].writeBytes(ByteArray(64) { 0xCD.toByte() })
        sidecars[2].writeBytes(ByteArray(32) { 0xEF.toByte() })
    }

    /** A recovery built from the real parts, for the tests that call it directly. */
    fun recovery(
            openAsset: () -> InputStream = { testDictionary() },
            replacer: FileReplacer = OsFileReplacer(),
            probe: RecoveryProbe = NoRecoveryProbe,
            remove: (File) -> Unit = { DictionaryRecovery.removeFile(it) },
            openDescriptors: (Collection<File>) -> List<File> = { OpenDescriptors.pointingAt(it) }
    ) = DictionaryRecovery(db, openAsset, replacer, probe, remove = remove, openDescriptors = openDescriptors)
}

/** Stands for a process that died: an Error, so nothing in the recovery catches it as an ordinary failure. */
internal class SimulatedDeath : Error("simulated process death")
