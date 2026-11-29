package com.mynasmah.mykamus.data.linguistic

import com.mynasmah.mykamus.core.text.ArabicNormalizer
import com.mynasmah.mykamus.testing.FailingJdbcSqlDatabase
import com.mynasmah.mykamus.testing.JdbcSqlDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.sql.DriverManager
import java.sql.SQLException

/** Creation, versioning, migrations, constraints and indexes of the linguistic database. */
class LinguisticSchemaTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val opened = mutableListOf<JdbcSqlDatabase>()

    @After
    fun closeAll() = opened.forEach { it.connection.close() }

    private fun fresh(): JdbcSqlDatabase = JdbcSqlDatabase.inMemory().also { opened += it }

    private fun created(clock: () -> Long = { 1_000L }): JdbcSqlDatabase =
            fresh().also { LinguisticSchema.ensureCurrent(it, clock) }

    private fun SqlDatabase.names(type: String) =
            query("SELECT name FROM sqlite_master WHERE type = ? ORDER BY name", listOf(type)) { it.getString(0) }

    private fun SqlDatabase.count(table: String) = query("SELECT COUNT(*) FROM $table") { it.getInt(0) }.single()

    private fun SqlDatabase.version() = query("PRAGMA user_version") { it.getInt(0) }.single()

    /** Runs [sql] and expects SQLite to reject it. */
    private fun SqlDatabase.assertRejected(message: String, sql: String, args: List<Any?> = emptyList()) {
        try {
            execute(sql, args)
            fail("Expected the database to reject: $message")
        } catch (expected: SQLException) {
            // rejected, as intended
        }
    }

    // ------------------------------------------------------------------- initialization

    @Test
    fun aNewDatabaseGetsTheCompleteSchemaAtTheCurrentVersion() {
        val db = created()

        assertEquals(LinguisticSchema.VERSION, db.version())
        assertEquals(
                listOf("data_sources", "dictionary_entry_mapping", "lemmas", "roots", "schema_metadata", "sqlite_sequence", "word_forms"),
                db.names("table")
        )
    }

    @Test
    fun theMetadataRecordsTheSchemaAndNormalizerVersionsAndCreationTime() {
        val db = created(clock = { 123_456L })

        assertEquals("1", LinguisticSchema.meta(db, LinguisticSchema.META_SCHEMA_VERSION))
        assertEquals(ArabicNormalizer.VERSION.toString(), LinguisticSchema.meta(db, LinguisticSchema.META_NORMALIZER_VERSION))
        assertEquals("123456", LinguisticSchema.meta(db, LinguisticSchema.META_CREATED_AT))
        assertNull(LinguisticSchema.meta(db, "no_such_key"))
        assertEquals(db.version().toString(), LinguisticSchema.meta(db, LinguisticSchema.META_SCHEMA_VERSION))
    }

    @Test
    fun theDatabaseIsCreatedEmptyWithNoLinguisticContent() {
        val db = created()

        for (table in listOf("data_sources", "roots", "lemmas", "word_forms", "dictionary_entry_mapping")) {
            assertEquals("$table must start empty", 0, db.count(table))
        }
        assertEquals("only the three metadata rows", 3, db.count("schema_metadata"))
    }

    @Test
    fun openingACurrentDatabaseAgainChangesNothing() {
        val file = folder.newFile("linguistic.db").path

        val first = JdbcSqlDatabase.file(file).also { opened += it }
        LinguisticSchema.ensureCurrent(first, clock = { 1L })
        first.execute("INSERT INTO data_sources (code, name, created_at) VALUES ('s', 'Source', 5)")
        first.connection.close()

        val second = JdbcSqlDatabase.file(file).also { opened += it }
        LinguisticSchema.ensureCurrent(second, clock = { 999L })

        assertEquals(1, second.count("data_sources"))
        assertEquals("the creation time is not rewritten", "1", LinguisticSchema.meta(second, LinguisticSchema.META_CREATED_AT))
    }

    @Test
    fun aDatabaseFromANewerBuildIsRefusedAndLeftUntouched() {
        val db = created()
        db.execute("INSERT INTO data_sources (code, name, created_at) VALUES ('s', 'Source', 5)")
        db.execute("PRAGMA user_version = ${LinguisticSchema.VERSION + 1}")

        try {
            LinguisticSchema.ensureCurrent(db)
            fail("A newer database must be refused")
        } catch (expected: IllegalStateException) {
            assertTrue(expected.message!!.contains("supports up to ${LinguisticSchema.VERSION}"))
        }

        assertEquals(LinguisticSchema.VERSION + 1, db.version())
        assertEquals(1, db.count("data_sources"))
    }

    @Test
    fun aFailureWhileCreatingLeavesNothingBehind() {
        val connection = DriverManager.getConnection("jdbc:sqlite::memory:")
        val db = FailingJdbcSqlDatabase(connection, failOnStatement = 4).also { opened += it }
        db.connection.createStatement().use { it.execute("PRAGMA foreign_keys = ON") }

        try {
            LinguisticSchema.ensureCurrent(db)
            fail("The injected failure should propagate")
        } catch (expected: IllegalStateException) {
            // injected
        }

        assertEquals("no partial schema", emptyList<String>(), db.names("table"))
        assertEquals("still unversioned, so a retry creates it", 0, db.version())

        // A retry on the same database works once the failure is gone.
        LinguisticSchema.ensureCurrent(JdbcSqlDatabase(connection))
        assertEquals(LinguisticSchema.VERSION, db.version())
    }

    // ------------------------------------------------------------------------ migrations

    private val addNote: (SqlDatabase) -> Unit = { it.execute("ALTER TABLE roots ADD COLUMN note TEXT") }
    private val addTag: (SqlDatabase) -> Unit = { it.execute("CREATE TABLE tags (id INTEGER PRIMARY KEY, name TEXT)") }

    @Test
    fun migrationsRunInOrderInOneTransactionAndUpdateTheRecordedVersion() {
        val db = created()

        LinguisticSchema.upgrade(db, from = 1, to = 3, migrations = mapOf(1 to addNote, 2 to addTag))

        assertTrue(db.names("table").contains("tags"))
        assertEquals("3", LinguisticSchema.meta(db, LinguisticSchema.META_SCHEMA_VERSION))
        db.execute("INSERT INTO roots (letters, letters_normalized, created_at, updated_at, note) VALUES ('كتب', 'كتب', 1, 1, 'n')")
    }

    @Test
    fun aFailingMigrationRollsBackTheStepsBeforeIt() {
        val db = created()
        val failing: (SqlDatabase) -> Unit = { throw IllegalStateException("boom") }

        try {
            LinguisticSchema.upgrade(db, 1, 3, mapOf(1 to addTag, 2 to failing))
            fail("The failure should propagate")
        } catch (expected: IllegalStateException) {
            assertEquals("boom", expected.message)
        }

        assertFalse("step 1 was rolled back", db.names("table").contains("tags"))
        assertEquals("1", LinguisticSchema.meta(db, LinguisticSchema.META_SCHEMA_VERSION))
    }

    @Test
    fun aMissingMigrationIsReportedAndNothingChanges() {
        val db = created()

        try {
            LinguisticSchema.upgrade(db, 1, 3, mapOf(1 to addTag))
            fail("A missing step must be reported")
        } catch (expected: IllegalStateException) {
            assertTrue(expected.message!!.contains("from version 2"))
        }

        assertFalse(db.names("table").contains("tags"))
        assertEquals("1", LinguisticSchema.meta(db, LinguisticSchema.META_SCHEMA_VERSION))
    }

    @Test
    fun anUpgradeMustGoUp() {
        val db = created()
        try {
            LinguisticSchema.upgrade(db, 2, 2)
            fail()
        } catch (expected: IllegalArgumentException) {
            // ok
        }
    }

    // ----------------------------------------------------------------------------- indexes

    private fun SqlDatabase.plan(sql: String) =
            query("EXPLAIN QUERY PLAN $sql") { it.getString(3) }.joinToString(" | ")

    @Test
    fun theFrequentLookupsUseAnIndexInsteadOfScanningATable() {
        val db = created()

        assertTrue(db.plan("SELECT * FROM lemmas WHERE text_normalized = 'x'").contains("idx_lemmas_normalized"))
        assertTrue(db.plan("SELECT * FROM lemmas WHERE root_id = 1").contains("idx_lemmas_root"))
        assertTrue(db.plan("SELECT * FROM word_forms WHERE form_normalized = 'x'").contains("idx_word_forms_normalized"))
        assertTrue(db.plan("SELECT * FROM word_forms WHERE lemma_id = 1").contains("idx_word_forms_lemma"))
        assertTrue(db.plan("SELECT * FROM roots WHERE letters_normalized = 'x'").contains("idx_roots_normalized"))
        assertTrue(db.plan("SELECT * FROM dictionary_entry_mapping WHERE lemma_id = 1").contains("idx_mapping_lemma"))
        assertTrue(
                "lookup by dictionary entry uses the unique index",
                db.plan("SELECT * FROM dictionary_entry_mapping WHERE dictionary_entry_id = 5").contains("sqlite_autoindex_dictionary_entry_mapping")
        )
    }

    // -------------------------------------------------------------------------- constraints

    private fun SqlDatabase.withLemma(): Long {
        execute("INSERT INTO lemmas (text, text_normalized, created_at, updated_at) VALUES ('كتب', 'كتب', 1, 1)")
        return query("SELECT last_insert_rowid()") { it.getLong(0) }.single()
    }

    private fun mapping(entry: Any?, lemma: Long, type: String = "exact", status: String = "unverified", confidence: Any? = null) =
            "INSERT INTO dictionary_entry_mapping (dictionary_entry_id, lemma_id, mapping_type, confidence, verification_status, created_at, updated_at) " +
                    "VALUES (${entry}, $lemma, '$type', ${confidence}, '$status', 1, 1)"

    @Test
    fun theMappingTableRejectsInvalidValues() {
        val db = created()
        val lemma = db.withLemma()

        db.assertRejected("unknown mapping type", mapping(1, lemma, type = "guess"))
        db.assertRejected("unknown verification status", mapping(1, lemma, status = "maybe"))
        db.assertRejected("confidence above 1", mapping(1, lemma, confidence = 1.5))
        db.assertRejected("negative confidence", mapping(1, lemma, confidence = -0.1))
        db.assertRejected("entry id 0", mapping(0, lemma))
        db.assertRejected("negative entry id", mapping(-4, lemma))
        db.assertRejected("missing entry id", mapping("NULL", lemma))
        db.assertRejected("missing lemma", mapping(1, 9_999))

        assertEquals(0, db.count("dictionary_entry_mapping"))
    }

    @Test
    fun theMappingTableAcceptsBoundaryValuesAndAnAbsentConfidence() {
        val db = created()
        val lemma = db.withLemma()

        db.execute(mapping(1, lemma, type = "exact", confidence = 0.0))
        db.execute(mapping(2, lemma, type = "exact", confidence = 1.0))
        db.execute(mapping(3, lemma, type = "exact", confidence = "NULL"))

        assertEquals(3, db.count("dictionary_entry_mapping"))
    }

    @Test
    fun anEntryMayHaveSeveralMappingsAndALemmaSeveralEntries() {
        val db = created()
        val first = db.withLemma()
        val second = db.withLemma()

        db.execute(mapping(7, first, type = "exact"))
        db.execute(mapping(7, first, type = "variant"))   // same entry, same lemma, another relation
        db.execute(mapping(7, second, type = "exact"))    // same entry, another lemma
        db.execute(mapping(8, first, type = "exact"))     // same lemma, another entry

        assertEquals(4, db.count("dictionary_entry_mapping"))
        db.assertRejected("the same entry, lemma and type twice", mapping(7, first, type = "exact"))
    }

    @Test
    fun aMappingDoesNotNeedTheEntryToExistBecauseThereIsNoCrossDatabaseForeignKey() {
        val db = created()
        val lemma = db.withLemma()

        db.execute(mapping(987_654_321, lemma))   // an id no dictionary has: the link is by value only

        assertEquals(1, db.count("dictionary_entry_mapping"))
    }

    @Test
    fun aLemmaNeedsNoMappingAndNoRoot() {
        val db = created()
        db.withLemma()

        assertEquals(1, db.count("lemmas"))
        assertEquals(0, db.count("dictionary_entry_mapping"))
    }

    @Test
    fun foreignKeysInsideTheDatabaseAreEnforced() {
        val db = created()

        db.assertRejected(
                "a lemma with a root that does not exist",
                "INSERT INTO lemmas (root_id, text, text_normalized, created_at, updated_at) VALUES (77, 'x', 'x', 1, 1)"
        )
        db.assertRejected("a word form of a missing lemma",
                "INSERT INTO word_forms (lemma_id, form, form_normalized, created_at, updated_at) VALUES (77, 'x', 'x', 1, 1)")
    }

    @Test
    fun deletingALemmaRemovesItsFormsAndMappingsButDeletingARootOnlyDetachesItsLemmas() {
        val db = created()

        db.execute("INSERT INTO roots (letters, letters_normalized, created_at, updated_at) VALUES ('كتب', 'كتب', 1, 1)")
        val root = db.query("SELECT last_insert_rowid()") { it.getLong(0) }.single()
        db.execute("INSERT INTO lemmas (root_id, text, text_normalized, created_at, updated_at) VALUES ($root, 'كتب', 'كتب', 1, 1)")
        val lemma = db.query("SELECT last_insert_rowid()") { it.getLong(0) }.single()
        db.execute("INSERT INTO word_forms (lemma_id, form, form_normalized, created_at, updated_at) VALUES ($lemma, 'يكتب', 'يكتب', 1, 1)")
        db.execute(mapping(5, lemma))

        db.execute("DELETE FROM roots WHERE id = $root")
        assertEquals("the lemma survives without a root", 1, db.count("lemmas"))
        assertNull(db.query("SELECT root_id FROM lemmas") { if (it.isNull(0)) null else it.getLong(0) }.single())

        db.execute("DELETE FROM lemmas WHERE id = $lemma")
        assertEquals(0, db.count("word_forms"))
        assertEquals(0, db.count("dictionary_entry_mapping"))
    }

    @Test
    fun rootsAndSourcesAreProtectedByTheirOwnConstraints() {
        val db = created()

        db.assertRejected("a one-letter root", "INSERT INTO roots (letters, letters_normalized, created_at, updated_at) VALUES ('ك', 'ك', 1, 1)")
        db.execute("INSERT INTO roots (letters, letters_normalized, created_at, updated_at) VALUES ('كتب', 'كتب', 1, 1)")
        db.assertRejected("the same root twice", "INSERT INTO roots (letters, letters_normalized, created_at, updated_at) VALUES ('كتب', 'كتب', 1, 1)")

        db.execute("INSERT INTO data_sources (code, name, created_at) VALUES ('a', 'A', 1)")
        db.assertRejected("the same source code twice", "INSERT INTO data_sources (code, name, created_at) VALUES ('a', 'B', 1)")
        db.assertRejected("an unknown licence status", "INSERT INTO data_sources (code, name, license_status, created_at) VALUES ('b', 'B', 'fine', 1)")
        db.assertRejected("an empty lemma text", "INSERT INTO lemmas (text, text_normalized, created_at, updated_at) VALUES ('', '', 1, 1)")
    }

    @Test
    fun aSourceStartsWithAnUnreviewedLicence() {
        val db = created()
        db.execute("INSERT INTO data_sources (code, name, created_at) VALUES ('a', 'A', 1)")

        assertEquals("unreviewed", db.query("SELECT license_status FROM data_sources") { it.getString(0) }.single())
    }

    @Test
    fun idsAreNeverReusedAfterADelete() {
        val db = created()

        val first = db.withLemma()
        db.execute("DELETE FROM lemmas WHERE id = $first")
        val second = db.withLemma()

        assertTrue("AUTOINCREMENT must not hand out $first again", second > first)
    }
}
