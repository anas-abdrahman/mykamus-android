package com.mynasmah.mykamus.data.model

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Bookmarks and history live in SharedPreferences as JSON written by Gson from the models' field
 * names. These tests pin that format, using JSON in exactly the shape earlier app versions wrote,
 * so a rename (or R8 obfuscation that is not kept) cannot silently orphan users' saved data.
 */
class KamusPersistenceTest {

    private val savedBookmarks = """[{"arab_0":"ماء","arab_1":"ماء","arab_2":" -- ","english":"Water","id":42,"melayu":"Air"}]"""
    private val savedHistory = """[{"bahasa":"english","id":5,"text":"water","type":"Offline"}]"""

    @Test
    fun bookmarksWrittenByEarlierVersionsStillLoad() {
        val loaded = Gson().fromJson(savedBookmarks, Array<Kamus>::class.java).single()

        assertEquals(42, loaded.id)
        assertEquals("ماء", loaded.arab_0)
        assertEquals(" -- ", loaded.arab_2)
        assertEquals("Air", loaded.melayu)
        assertEquals("Water", loaded.english)
    }

    @Test
    fun bookmarksAreStillWrittenWithTheSameFieldNames() {
        val kamus = Kamus().apply {
            id = 1; arab_0 = "a"; arab_1 = "b"; arab_2 = "c"; melayu = "d"; english = "e"
        }

        val json = Gson().toJson(listOf(kamus))

        for (name in listOf("id", "arab_0", "arab_1", "arab_2", "melayu", "english")) {
            assertTrue("missing \"$name\" in $json", json.contains("\"$name\":"))
        }
    }

    @Test
    fun aBookmarkOfALanguageIsWrittenWithItsLanguageAndALanguageLessOneStillLoads() {
        val json = Gson().toJson(listOf(Kamus().apply { id = 3; bahasa = "melayu" }))
        assertTrue("missing \"bahasa\" in $json", json.contains("\"bahasa\":\"melayu\""))

        // a bookmark of an earlier version has none
        assertEquals(null, Gson().fromJson(savedBookmarks, Array<Kamus>::class.java).single().bahasa)
    }

    @Test
    fun historyWrittenByEarlierVersionsStillLoads() {
        val loaded = Gson().fromJson(savedHistory, Array<History>::class.java).single()

        assertEquals(5, loaded.id)
        assertEquals("water", loaded.text)
        assertEquals("Offline", loaded.type)
        assertEquals("english", loaded.bahasa)
    }

    @Test
    fun historyIsStillWrittenWithTheSameFieldNames() {
        val json = Gson().toJson(listOf(History(1, "t", "Offline", "english")))

        for (name in listOf("id", "text", "type", "bahasa")) {
            assertTrue("missing \"$name\" in $json", json.contains("\"$name\":"))
        }
    }
}
