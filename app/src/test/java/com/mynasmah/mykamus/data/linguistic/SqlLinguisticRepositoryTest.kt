package com.mynasmah.mykamus.data.linguistic

import com.mynasmah.mykamus.domain.linguistic.LicenseStatus
import com.mynasmah.mykamus.domain.linguistic.MappingType
import com.mynasmah.mykamus.domain.linguistic.VerificationStatus.AUTOMATIC
import com.mynasmah.mykamus.domain.linguistic.VerificationStatus.REJECTED
import com.mynasmah.mykamus.domain.linguistic.VerificationStatus.UNVERIFIED
import com.mynasmah.mykamus.domain.linguistic.VerificationStatus.VERIFIED
import com.mynasmah.mykamus.testing.JdbcSqlDatabase
import com.mynasmah.mykamus.utils.Constants
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.security.MessageDigest
import java.sql.DriverManager

/** The repository over a real (in-memory) linguistic database. */
class SqlLinguisticRepositoryTest {

    private val db = JdbcSqlDatabase.inMemory()

    private var now = 1_000L

    private val repo = SqlLinguisticRepository(db, clock = { now++ }).also { LinguisticSchema.ensureCurrent(db) { 0L } }

    @After
    fun close() = db.connection.close()

    private fun lemma(text: String) = repo.addLemma(text)

    // ---------------------------------------------------------------------- data sources

    @Test
    fun aDataSourceIsStoredWithAnUnreviewedLicenceByDefault() {
        val source = repo.addDataSource(code = "seed", name = "Seed data", version = "1", license = "CC BY 4.0")

        assertEquals(LicenseStatus.UNREVIEWED, source.licenseStatus)
        assertEquals(listOf(source), repo.dataSources())
    }

    @Test
    fun aSourceCodeCanOnlyBeUsedOnce() {
        repo.addDataSource("seed", "Seed")

        try {
            repo.addDataSource("seed", "Other")
            fail("The duplicate code must be refused")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message!!.contains("already exists"))
        }

        assertEquals(1, repo.dataSources().size)
    }

    @Test
    fun theSchemaVersionIsReported() {
        assertEquals(LinguisticSchema.VERSION, repo.schemaVersion())
    }

    // ----------------------------------------------------------------- roots and lemmas

    @Test
    fun aRootIsStoredWithoutHarakatOrSpacesAndTheSameRootIsNotDuplicated() {
        val root = repo.addRoot("كَتَبَ")

        assertEquals("كتب", root.letters)
        assertEquals(root.id, repo.addRoot("ك ت ب").id)
        assertEquals(root.id, repo.addRoot("كتب").id)
        assertEquals(root, repo.rootByLetters("كَتَبَ"))
    }

    @Test
    fun aRootKeepsItsHamzaSpellingButIsFoundThroughItsSearchKey() {
        val root = repo.addRoot("أكل")

        assertEquals("أكل", root.letters)
        assertEquals("اكل", root.lettersNormalized)
    }

    @Test
    fun invalidRootsAndLemmasAreRefused() {
        for (bad in listOf("", "ك", "ـ")) {
            try { repo.addRoot(bad); fail("root '$bad'") } catch (expected: IllegalArgumentException) { }
        }
        for (bad in listOf("", "   ", "َّ")) {
            try { repo.addLemma(bad); fail("lemma '$bad'") } catch (expected: IllegalArgumentException) { }
        }
    }

    @Test
    fun aLemmaKeepsItsDisplayTextAndGetsASearchKey() {
        val lemma = lemma("كَتَبَ")

        assertEquals("كَتَبَ", lemma.text)
        assertEquals("كتب", lemma.textNormalized)
        assertEquals(UNVERIFIED, lemma.verification)
        assertNull(lemma.rootId)
    }

    @Test
    fun aLemmaIsFoundWhateverTheHarakatAndSpellingVariants() {
        val written = lemma("أَكَلَ")

        for (query in listOf("أكل", "اكل", "أَكَلَ", "إكل", "آكل")) {
            assertEquals(query, listOf(written.id), repo.findLemmasByText(query).map { it.id })
        }
        assertTrue(repo.findLemmasByText("اكلة").isEmpty())
        assertTrue(repo.findLemmasByText("").isEmpty())
        assertTrue(repo.findLemmasByText("   ").isEmpty())
    }

    @Test
    fun anExactSpellingIsRankedBeforeAFoldedOne() {
        val withHamza = lemma("أكل")
        val withoutHamza = lemma("اكل")

        assertEquals(listOf(withHamza.id, withoutHamza.id), repo.findLemmasByText("أكل").map { it.id })
        assertEquals(listOf(withoutHamza.id, withHamza.id), repo.findLemmasByText("اكل").map { it.id })
    }

    @Test
    fun aRejectedLemmaOrFormIsNotReturned() {
        val kept = lemma("كتب")
        repo.addLemma("كتب", verification = REJECTED)
        repo.addWordForm(kept.id, "يكتب")
        repo.addWordForm(kept.id, "يكتب", verification = REJECTED)

        assertEquals(listOf(kept.id), repo.findLemmasByText("كتب").map { it.id })
        assertEquals(1, repo.findWordFormsByText("يكتب").size)
    }

    @Test
    fun aWordFormIsFoundThroughItsSearchKeyAndBelongsToItsLemma() {
        val lemma = lemma("كتب")
        val form = repo.addWordForm(lemma.id, "يَكْتُبُ", morphology = "3ms-imperfect")

        val found = repo.findWordFormsByText("يكتب").single()

        assertEquals(form, found)
        assertEquals(lemma.id, found.lemmaId)
    }

    @Test
    fun aWordFormNeedsAnExistingLemma() {
        try {
            repo.addWordForm(lemmaId = 404, form = "يكتب")
            fail("A form of a missing lemma must be refused")
        } catch (expected: Exception) {
            // a foreign key violation from the database
        }
    }

    // ------------------------------------------------------------------------ mappings

    @Test
    fun oneDictionaryEntryCanMapToSeveralLemmasMostTrustworthyFirst() {
        val a = lemma("أ")
        val b = lemma("ب")
        val c = lemma("ج")

        repo.saveMapping(100, c.id, MappingType.RELATED, verification = UNVERIFIED)
        repo.saveMapping(100, a.id, MappingType.EXACT, confidence = 0.9, verification = AUTOMATIC)
        repo.saveMapping(100, b.id, MappingType.EXACT, verification = VERIFIED)

        assertEquals(listOf(b.id, a.id, c.id), repo.mappingsForEntry(100).map { it.lemmaId })
        assertEquals(listOf(b.id, a.id, c.id), repo.lemmasForEntry(100).map { it.id })
    }

    @Test
    fun oneLemmaCanBeMappedFromSeveralEntriesAndTwiceFromTheSameEntryWithDifferentTypes() {
        val lemma = lemma("كتب")

        repo.saveMapping(10, lemma.id, MappingType.EXACT)
        repo.saveMapping(11, lemma.id, MappingType.VARIANT)
        repo.saveMapping(11, lemma.id, MappingType.RELATED)

        assertEquals(3, repo.mappingsForLemma(lemma.id).size)
        assertEquals(2, repo.mappingsForEntry(11).size)
        assertEquals("a lemma reached by two mappings is listed once", listOf(lemma.id), repo.lemmasForEntry(11).map { it.id })
    }

    @Test
    fun anEntryWithoutAMappingAndALemmaWithoutAnEntryAreBothNormal() {
        val lonely = lemma("وحيد")

        assertTrue(repo.mappingsForEntry(79_016).isEmpty())
        assertTrue(repo.lemmasForEntry(79_016).isEmpty())
        assertTrue(repo.mappingsForEntry(999_999_999).isEmpty())
        assertTrue(repo.mappingsForLemma(lonely.id).isEmpty())
        assertTrue(repo.mappingsForLemma(424_242).isEmpty())
    }

    @Test
    fun savingTheSameMappingAgainUpdatesItInsteadOfAddingARow() {
        val lemma = lemma("كتب")

        val first = repo.saveMapping(5, lemma.id, MappingType.EXACT, confidence = 0.4, verification = AUTOMATIC)
        val second = repo.saveMapping(5, lemma.id, MappingType.EXACT, confidence = 0.8, verification = AUTOMATIC)

        assertEquals(first.id, second.id)
        assertEquals(0.8, repo.mappingsForEntry(5).single().confidence!!, 0.0)
        assertTrue(second.updatedAt > first.updatedAt)
        assertEquals(first.createdAt, second.createdAt)
    }

    @Test
    fun automaticDataNeverOverwritesAVerifiedMapping() {
        val lemma = lemma("كتب")
        val verified = repo.saveMapping(5, lemma.id, MappingType.EXACT, confidence = 1.0, verification = VERIFIED, sourceId = null)

        val result = repo.saveMapping(5, lemma.id, MappingType.EXACT, confidence = 0.1, verification = AUTOMATIC)

        assertEquals("the stored mapping is returned unchanged", verified, result)
        val stored = repo.mappingsForEntry(5).single()
        assertEquals(VERIFIED, stored.verification)
        assertEquals(1.0, stored.confidence!!, 0.0)
        assertEquals(verified.updatedAt, stored.updatedAt)
    }

    @Test
    fun anImportDoesNotBringBackAMappingAPersonRejected() {
        val lemma = lemma("كتب")
        repo.saveMapping(5, lemma.id, MappingType.EXACT, verification = REJECTED)

        repo.saveMapping(5, lemma.id, MappingType.EXACT, confidence = 0.99, verification = AUTOMATIC)
        repo.saveMapping(5, lemma.id, MappingType.EXACT, verification = UNVERIFIED)

        assertTrue("hidden by default", repo.mappingsForEntry(5).isEmpty())
        assertTrue(repo.lemmasForEntry(5).isEmpty())
        assertEquals(REJECTED, repo.mappingsForEntry(5, includeRejected = true).single().verification)
    }

    @Test
    fun aPersonCanVerifyOrRejectWhateverTheCurrentStatus() {
        val lemma = lemma("كتب")
        val automatic = repo.saveMapping(5, lemma.id, MappingType.EXACT, verification = AUTOMATIC)

        repo.saveMapping(5, lemma.id, MappingType.EXACT, verification = VERIFIED)
        assertEquals(VERIFIED, repo.mappingsForEntry(5).single().verification)

        repo.setMappingVerification(automatic.id, REJECTED)   // explicit curation
        assertTrue(repo.mappingsForEntry(5).isEmpty())

        repo.setMappingVerification(automatic.id, VERIFIED)
        assertEquals(VERIFIED, repo.mappingsForEntry(5).single().verification)
    }

    @Test
    fun curatingAMappingThatDoesNotExistIsReported() {
        try {
            repo.setMappingVerification(31_337, VERIFIED)
            fail()
        } catch (expected: NoSuchElementException) {
            // ok
        }
    }

    @Test
    fun invalidMappingsAreRefused() {
        val lemma = lemma("كتب")

        for (entry in listOf(0, -1)) {
            try { repo.saveMapping(entry, lemma.id, MappingType.EXACT); fail("entry $entry") } catch (expected: IllegalArgumentException) { }
        }
        for (confidence in listOf(1.2, -0.01)) {
            try { repo.saveMapping(1, lemma.id, MappingType.EXACT, confidence = confidence); fail("confidence $confidence") } catch (expected: IllegalArgumentException) { }
        }
        try {
            repo.saveMapping(1, 404, MappingType.EXACT)
            fail("A mapping to a missing lemma must be refused")
        } catch (expected: Exception) {
            // foreign key violation
        }

        assertEquals(0, db.query("SELECT COUNT(*) FROM dictionary_entry_mapping") { it.getInt(0) }.single())
    }

    @Test
    fun aMappingRecordsItsSourceAndTimestamps() {
        val source = repo.addDataSource("seed", "Seed")
        val lemma = lemma("كتب")

        val mapping = repo.saveMapping(7, lemma.id, MappingType.VARIANT, confidence = 0.5, verification = AUTOMATIC, sourceId = source.id)

        assertEquals(source.id, mapping.sourceId)
        assertTrue(mapping.createdAt > 0 && mapping.updatedAt >= mapping.createdAt)
        assertEquals(mapping, repo.mappingsForEntry(7).single())
    }

    // -------------------------------------------- the link to the real original dictionary

    @Test
    fun mappingsUseTheRealDictionaryIdsByValueAndNeverTouchTheDictionaryFile() {
        val file = File("src/main/assets/${Constants.DB_NAME}")
        assertTrue(file.isFile)

        val hashBefore = sha256(file)

        // Real ids from the real dictionary, read through a separate read-only connection.
        val ids = DriverManager.getConnection("jdbc:sqlite:${file.path}?open_mode=1").use { connection ->
            connection.createStatement().use { statement ->
                statement.executeQuery("SELECT id FROM kamus WHERE id IN (1, 40001, 79016) ORDER BY id").use { results ->
                    val out = mutableListOf<Int>()
                    while (results.next()) out.add(results.getInt(1))
                    out
                }
            }
        }
        assertEquals(listOf(1, 40001, 79016), ids)

        val lemma = lemma("كتب")
        ids.forEach { repo.saveMapping(it, lemma.id, MappingType.EXACT, verification = AUTOMATIC) }

        assertEquals(ids, repo.mappingsForLemma(lemma.id).map { it.dictionaryEntryId }.sorted())
        assertNotNull(repo.mappingsForEntry(79016).singleOrNull())
        assertEquals("the dictionary file is byte-for-byte unchanged", hashBefore, sha256(file))
    }

    private fun sha256(file: File): String =
            MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }
}
