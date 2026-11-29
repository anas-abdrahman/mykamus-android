package com.mynasmah.mykamus.data.linguistic

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mynasmah.mykamus.domain.linguistic.MappingType
import com.mynasmah.mykamus.domain.linguistic.VerificationStatus
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Android binding of the linguistic database, on a real device or emulator: the part the JVM unit
 * tests cannot reach (`SQLiteOpenHelper`, `AndroidSqlDatabase`, the platform's SQLite).
 *
 * Every test uses its own database file and deletes it, so the app's real `mykamus_linguistic.db` is
 * never touched.
 */
@RunWith(AndroidJUnit4::class)
class LinguisticDatabaseInstrumentedTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val fileName = "instrumented_${System.nanoTime()}.db"

    private val helpers = mutableListOf<LinguisticDatabaseHelper>()

    @After
    fun cleanUp() {
        helpers.forEach { it.close() }
        context.deleteDatabase(fileName)
    }

    private fun helper() = LinguisticDatabaseHelper(context, fileName).also { helpers += it }

    private fun sqlOf(helper: LinguisticDatabaseHelper) = AndroidSqlDatabase { helper.writableDatabase }

    private fun SqlDatabase.count(table: String) = query("SELECT COUNT(*) FROM $table") { it.getInt(0) }.single()

    // ----------------------------------------------------------------------- creation

    @Test
    fun aNewDatabaseGetsTheCompleteSchemaAtTheCurrentVersion() {
        val db = helper().writableDatabase

        assertEquals(LinguisticSchema.VERSION, db.version)

        val tables = db.rawQuery("SELECT name FROM sqlite_master WHERE type = 'table'", null).use { cursor ->
            generateSequence { if (cursor.moveToNext()) cursor.getString(0) else null }.toSet()
        }
        assertTrue(
                "missing tables: $tables",
                tables.containsAll(listOf("schema_metadata", "data_sources", "roots", "lemmas", "word_forms", "dictionary_entry_mapping"))
        )
    }

    @Test
    fun foreignKeysAreSwitchedOn() {
        val db = helper().writableDatabase

        val enabled = db.rawQuery("PRAGMA foreign_keys", null).use { it.moveToFirst(); it.getInt(0) }

        assertEquals(1, enabled)
    }

    @Test
    fun theMetadataIsRecordedAndTheContentTablesStartEmpty() {
        val sql = sqlOf(helper())

        assertEquals(LinguisticSchema.VERSION.toString(), LinguisticSchema.meta(sql, LinguisticSchema.META_SCHEMA_VERSION))
        assertEquals("1", LinguisticSchema.meta(sql, LinguisticSchema.META_NORMALIZER_VERSION))

        for (table in listOf("data_sources", "roots", "lemmas", "word_forms", "dictionary_entry_mapping")) {
            assertEquals("$table must start empty", 0, sql.count(table))
        }
    }

    // -------------------------------------------------------------- repository on the device

    @Test
    fun theRepositoryWorksOnTheDeviceFromWritingToLookingUp() {
        val repo = SqlLinguisticRepository(sqlOf(helper()))

        val source = repo.addDataSource("device-test", "Device test source")
        val root = repo.addRoot("أَكَلَ", sourceId = source.id)
        val lemma = repo.addLemma("أَكَلَ", rootId = root.id, sourceId = source.id)
        repo.addWordForm(lemma.id, "يَأْكُلُ", morphology = "imperfect")
        repo.saveMapping(40001, lemma.id, MappingType.EXACT, confidence = 0.8, verification = VerificationStatus.AUTOMATIC, sourceId = source.id)

        assertEquals(1, repo.schemaVersion())
        assertEquals(listOf(source), repo.dataSources())
        assertEquals(root, repo.rootByLetters("أكل"))
        // Query arguments are bound as text by rawQuery: integer columns must still match.
        assertEquals(listOf(lemma.id), repo.lemmasForEntry(40001).map { it.id })
        assertEquals(1, repo.mappingsForEntry(40001).size)
        assertEquals(1, repo.mappingsForLemma(lemma.id).size)
        // Harakat and hamza variants find the same lemma, and the form is found through its search key.
        for (query in listOf("اكل", "أكل", "أَكَلَ", "إكل")) {
            assertEquals(query, listOf(lemma.id), repo.findLemmasByText(query).map { it.id })
        }
        assertEquals(1, repo.findWordFormsByText("ياكل").size)
    }

    @Test
    fun automaticDataDoesNotOverwriteAVerifiedMappingOnTheDevice() {
        val repo = SqlLinguisticRepository(sqlOf(helper()))
        val lemma = repo.addLemma("كتب")

        val verified = repo.saveMapping(7, lemma.id, MappingType.EXACT, 1.0, VerificationStatus.VERIFIED)
        val afterImport = repo.saveMapping(7, lemma.id, MappingType.EXACT, 0.1, VerificationStatus.AUTOMATIC)

        assertEquals(verified, afterImport)
        assertEquals(VerificationStatus.VERIFIED, repo.mappingsForEntry(7).single().verification)
    }

    // ----------------------------------------------------------------- persistence and transactions

    @Test
    fun dataSurvivesClosingAndReopeningAndTheSchemaIsNotCreatedAgain() {
        val first = helper()
        val firstSql = sqlOf(first)
        SqlLinguisticRepository(firstSql).addLemma("كتب")
        val created = LinguisticSchema.meta(firstSql, LinguisticSchema.META_CREATED_AT)
        first.close()

        val second = sqlOf(helper())

        assertEquals(1, second.count("lemmas"))
        assertEquals(created, LinguisticSchema.meta(second, LinguisticSchema.META_CREATED_AT))
    }

    @Test
    fun aFailedTransactionLeavesNothingBehind() {
        val sql = sqlOf(helper())

        try {
            sql.transaction {
                sql.insert("INSERT INTO data_sources (code, name, created_at) VALUES ('a', 'A', 1)")
                throw IllegalStateException("boom")
            }
            fail("The failure should propagate")
        } catch (expected: IllegalStateException) {
            assertEquals("boom", expected.message)
        }

        assertEquals(0, sql.count("data_sources"))
    }

    @Test
    fun nestedTransactionsCommitOnlyWhenTheOutermostOneSucceeds() {
        val sql = sqlOf(helper())

        sql.transaction {
            sql.insert("INSERT INTO data_sources (code, name, created_at) VALUES ('outer', 'Outer', 1)")
            sql.transaction { sql.insert("INSERT INTO data_sources (code, name, created_at) VALUES ('inner', 'Inner', 1)") }
        }

        assertEquals(2, sql.count("data_sources"))
    }

    // --------------------------------------------------------------------------- constraints

    @Test
    fun constraintViolationsAreRejectedByThePlatformDatabase() {
        val helper = helper()
        val repo = SqlLinguisticRepository(sqlOf(helper))
        val sql = sqlOf(helper)

        try {
            repo.addLemma("كتب", rootId = 404)   // a root that does not exist
            fail("A foreign key violation was expected")
        } catch (expected: SQLiteConstraintException) {
            // foreign key enforced on the device
        }

        val lemma = repo.addLemma("كتب")
        try {
            sql.execute(
                    "INSERT INTO dictionary_entry_mapping (dictionary_entry_id, lemma_id, mapping_type, confidence, created_at, updated_at) " +
                            "VALUES (1, ?, 'exact', 2.0, 1, 1)", listOf(lemma.id)
            )
            fail("A confidence above 1 was expected to be rejected")
        } catch (expected: SQLiteConstraintException) {
            // CHECK constraint enforced on the device
        }
    }

    @Test
    fun anUnsupportedArgumentTypeIsRejectedBeforeReachingTheDatabase() {
        val sql = sqlOf(helper())

        try {
            sql.execute("INSERT INTO data_sources (code, name, created_at) VALUES (?, 'A', 1)", listOf(true))
            fail("Booleans are not a supported argument type")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message!!.contains("Unsupported"))
        }
    }

    // ---------------------------------------------------------------------------- versioning

    @Test
    fun aDatabaseFromANewerBuildIsRefusedAndLeftUntouched() {
        // A file that "a newer build" left behind.
        val raw = context.openOrCreateDatabase(fileName, Context.MODE_PRIVATE, null)
        raw.execSQL("CREATE TABLE marker (x TEXT)")
        raw.execSQL("INSERT INTO marker VALUES ('kept')")
        raw.version = LinguisticSchema.VERSION + 1
        raw.close()

        try {
            helper().writableDatabase
            fail("A newer database must be refused")
        } catch (expected: SQLiteException) {
            assertTrue(expected.message!!.contains("supports up to ${LinguisticSchema.VERSION}"))
        }

        val check = SQLiteDatabase.openDatabase(context.getDatabasePath(fileName).path, null, SQLiteDatabase.OPEN_READONLY)
        try {
            assertEquals(LinguisticSchema.VERSION + 1, check.version)
            assertEquals("kept", check.rawQuery("SELECT x FROM marker", null).use { it.moveToFirst(); it.getString(0) })
        } finally {
            check.close()
        }
    }
}
