package com.mynasmah.mykamus.data.online

import com.mynasmah.mykamus.utils.Constants
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

/** Reading what the website's API answers. */
class DictionaryApiTest {

    @Test
    fun aSearchAnswerBecomesRowsShapedLikeTheDictionaryFile() {
        val words = DictionaryApi.parseWords(
                """{"total":1,"results":[{"id":2,"arabic":"a","form":"","malay":"Mengutus","english":"","slug":"x","url":"y"}]}""")

        val row = words.single().toKamus()

        assertEquals(2, row.id)
        assertEquals(" -- ", row.arab_2)
        assertEquals(" -- ", row.english)
        assertEquals("Mengutus", row.melayu)
    }

    @Test
    fun theListOfChangesSaysWhereToContinue() {
        val page = DictionaryApi.parseChanges("""{"version":500,"has_more":true,"results":[
            {"version":500,"id":9,"arabic":"a","form":"b","malay":"c","english":"d","hidden":true,"reviewed":false}]}""")

        assertEquals(ChangesPage(500, true, listOf(Change(9, "a", "b", "c", "d", hidden = true))), page)
    }

    @Test(expected = IOException::class)
    fun anAnswerThatIsNotTheApiIsAConnectionFailure() {
        DictionaryApi.parseWords("<html>maintenance</html>")
    }

    @Test
    fun theLanguagesOfTheAppAreNamedAsTheApiNamesThem() {
        assertEquals(listOf("ar", "ms", "en"), listOf(Constants.AR, Constants.MY, Constants.EN).map(DictionaryApi::languageCode))
    }

    @Test
    fun aRelatedWordKeepsItsRelationAndTheWholeHeadword() {
        val related = DictionaryApi.parseRelated(
                """{"results":[{"relation":"feminine","word":{"id":29426,"arabic":"حَمْراء","form":"","malay":"Merah","english":"Red"}}]}""")

        assertEquals(listOf("feminine" to 29426), related.words.map { it.relation to it.word.id })
        assertEquals(null, related.suggestUrl)
        val open = DictionaryApi.parseRelated("""{"results":[],"suggest_url":"https://example.test/community/words/1/suggest"}""")
        assertEquals("https://example.test/community/words/1/suggest", open.suggestUrl)
    }
}
