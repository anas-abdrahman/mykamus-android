package com.mynasmah.mykamus.data

import com.mynasmah.mykamus.data.model.Kamus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import org.sqlite.SQLiteConfig
import java.io.File
import java.sql.Connection
import java.sql.DriverManager

class ResultListTest {

    private fun entry(id: Int, arabic: String, description: String = " -- ", malay: String, english: String) = Kamus().apply {
        this.id = id; arab_1 = arabic; arab_2 = description; melayu = malay; this.english = english
    }

    private val send = "To Send, Send Out, Dispatch, Expedite, Forward"
    private val sendMalay = "Mengutus, Menghantar, Mengirim"

    @Test
    fun theSameWordSpelledWithAPlainAlefAndWithAHamzaIsShownOnce() {
        // id 2 and id 8945 of the dictionary
        val plainAlef = entry(2, "\u0627\u064E\u0631\u0652\u0633\u064E\u0644\u064E", "\u0628\u064E\u0639\u064E\u062B\u064E", sendMalay, send)
        val hamza = entry(8945, "\u0623\u064E\u0631\u0652\u0633\u064E\u0644\u064E", "\u0628\u064E\u0639\u064E\u062B\u064E", sendMalay, send)

        val shown = ResultList.withoutRepeats(listOf(plainAlef, hamza))

        assertEquals(listOf(2), shown.map { it.id })
    }

    @Test
    fun anEntryThatIsInTheFileTwiceWithTheSameTextIsShownOnce() {
        val shown = ResultList.withoutRepeats(listOf(
                entry(9192, "\u0623\u064E\u0633\u064E\u062F", malay = "Singa", english = "Lion"),
                entry(9193, "\u0623\u064E\u0633\u064E\u062F", malay = "Singa", english = "Lion")
        ))

        assertEquals(listOf(9192), shown.map { it.id })
    }

    @Test
    fun theBestRankedOneIsTheOneThatStaysAndTheOrderIsKept() {
        val a = entry(1, "\u0623", malay = "a", english = "A")
        val b = entry(2, "\u0628", malay = "b", english = "B")
        val aAgain = entry(3, "\u0623", malay = "a", english = "A")
        val c = entry(4, "\u062C", malay = "c", english = "C")

        val shown = ResultList.withoutRepeats(listOf(a, b, aAgain, c))

        assertEquals(listOf(1, 2, 4), shown.map { it.id })
        assertSame(a, shown.first())
    }

    @Test
    fun anotherArabicWordWithTheSameMeaningIsAnotherEntryAndStays() {
        // both "to irrigate, water": أَرْوَى and رَوَى are different words
        val one = entry(1, "\u0623\u064E\u0631\u0652\u0648\u064E\u0649", malay = "Memberi Minum", english = "To Irrigate, Water")
        val other = entry(2, "\u0631\u064E\u0648\u064E\u0649", malay = "Memberi Minum", english = "To Irrigate, Water")

        assertEquals(listOf(1, 2), ResultList.withoutRepeats(listOf(one, other)).map { it.id })
    }

    @Test
    fun theSameArabicWithAnotherMeaningStays() {
        val one = entry(1, "\u0639\u064E\u064A\u0652\u0646", malay = "Mata", english = "Eye")
        val other = entry(2, "\u0639\u064E\u064A\u0652\u0646", malay = "Mata Air", english = "Spring")

        assertEquals(2, ResultList.withoutRepeats(listOf(one, other)).size)
    }

    @Test
    fun caseSpacesAndTheDictionarysApostropheFormsAreNotADifference() {
        val a = entry(1, "\u0623", malay = "Rahsia  Kita", english = "To Confide One`S Secret")
        val b = entry(2, "\u0623", malay = "rahsia kita", english = "to confide one'S secret ")

        assertEquals(listOf(1), ResultList.withoutRepeats(listOf(a, b)).map { it.id })
    }

    @Test
    fun aListWithoutRepeatsIsUnchanged() {
        val list = listOf(entry(1, "\u0623", malay = "a", english = "A"), entry(2, "\u0628", malay = "b", english = "B"))

        assertEquals(list.map { it.id }, ResultList.withoutRepeats(list).map { it.id })
        assertTrue(ResultList.withoutRepeats(emptyList()).isEmpty())
    }

    // ----------------------------------------------------- on the real dictionary

    companion object {

        private lateinit var db: Connection

        @BeforeClass
        @JvmStatic
        fun openDatabase() {
            val file = File("src/main/assets/${com.mynasmah.mykamus.utils.Constants.DB_NAME}")
            db = DriverManager.getConnection("jdbc:sqlite:${file.path}", SQLiteConfig().apply { setReadOnly(true) }.toProperties())
        }
    }

    @Test
    fun theTwoCardsOfTheSearchForArsalaAreOneOnTheRealDictionary() {
        val found = mutableListOf<Kamus>()
        db.createStatement().use { s ->
            s.executeQuery("SELECT id, arab_ori, arab_des, melayu, english FROM kamus WHERE id IN (2, 8945) ORDER BY id").use { r ->
                while (r.next()) found += entry(r.getInt(1), r.getString(2), r.getString(3), r.getString(4), r.getString(5))
            }
        }

        assertEquals(2, found.size)
        assertEquals(listOf(2), ResultList.withoutRepeats(found).map { it.id })
    }

    @Test
    fun everyExactDuplicateOfTheDictionaryIsCollapsedAndNothingElseIsLostByMistake() {
        // All entries with their text, grouped the way the list does it, against the count of the entries that are exact copies.
        val all = mutableListOf<Kamus>()
        db.createStatement().use { s ->
            s.executeQuery("SELECT id, arab_ori, arab_des, melayu, english FROM kamus ORDER BY id").use { r ->
                while (r.next()) all += entry(r.getInt(1), r.getString(2) ?: "", r.getString(3) ?: "", r.getString(4) ?: "", r.getString(5) ?: "")
            }
        }

        val shown = ResultList.withoutRepeats(all)
        val exactCopies = all.size - all.map { listOf(it.arab_1, it.arab_2, it.melayu, it.english) }.distinct().size

        assertTrue("at least the $exactCopies exact copies are gone", all.size - shown.size >= exactCopies)
        // spelling variants are folded too, but the dictionary is not mostly repeats
        assertTrue("less than 2% of the dictionary collapses: ${all.size - shown.size}", all.size - shown.size < all.size / 50)
    }
}
