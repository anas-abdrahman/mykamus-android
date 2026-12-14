package com.mynasmah.mykamus.data.offline

import com.mynasmah.mykamus.data.online.Change
import com.mynasmah.mykamus.testing.JdbcSqlDatabase
import com.mynasmah.mykamus.utils.Constants
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** The website's corrections applied to a copy of the real dictionary file. */
class OfflineChangesTest {

    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var db: JdbcSqlDatabase

    @Before
    fun copyTheDictionary() {
        val copy = File(folder.root, "copy.db")
        File("testdata/${Constants.DB_NAME}").copyTo(copy)
        db = JdbcSqlDatabase.file(copy.path)
    }

    @After
    fun close() = db.connection.close()

    private fun row(id: Int): List<String>? =
            db.query("SELECT arab_cari, arab_ori, arab_des, melayu, english FROM kamus WHERE id = ?", listOf(id)) { row ->
                (0..4).map { row.getString(it) }
            }.firstOrNull()

    private fun count() = db.query("SELECT COUNT(*) FROM kamus") { it.getInt(0) }.single()

    @Test
    fun theFileAsDownloadedIsAtVersionZero() = assertEquals(0L, OfflineChanges.version(db))

    @Test
    fun aCorrectionOfTheMeaningKeepsTheSearchKey() {
        val before = row(2)!!

        OfflineChanges.apply(db, listOf(Change(2, before[1], before[2], "Mengutus", "To Send", hidden = false)), 7)

        assertEquals(listOf(before[0], before[1], before[2], "Mengutus", "To Send"), row(2))
        assertEquals(7L, OfflineChanges.version(db))
    }

    @Test
    fun aCorrectionOfTheArabicRebuildsTheSearchKey() {
        val arabic = "\u0627\u0650\u0639\u0652\u062a\u0650\u062f\u064e\u0627\u0621" // with harakat
        OfflineChanges.apply(db, listOf(Change(2810, arabic, "", "Pelanggaran", "Infringement", hidden = false)), 1)

        assertEquals("\u0627\u0639\u062a\u062f\u0627\u0621", row(2810)!![0])
    }

    @Test
    fun aHiddenEntryGoesAndANewOneArrives() {
        val before = count()

        OfflineChanges.apply(db, listOf(
                Change(1, "", "", "", "", hidden = true),
                Change(90_001, "\u0623\u064e\u0645\u064e\u0644", "", "Harapan", "Hope", hidden = false)), 3)

        assertEquals(null, row(1))
        assertEquals("\u0627\u0645\u0644", row(90_001)!![0])
        assertEquals(before, count())
        assertTrue("the helper index is removed again",
                db.query("SELECT name FROM sqlite_master WHERE type = 'index'") { it.getString(0) }.isEmpty())
    }

    @Test
    fun theSearchKeyIsSpelledLikeTheOneOfTheFile() {
        // Row 2 of the file: the key holds the word and its related forms, without harakat.
        val entry = row(2)!!
        assertEquals(entry[0], OfflineChanges.searchKey(entry[1], entry[2]))
    }
}
