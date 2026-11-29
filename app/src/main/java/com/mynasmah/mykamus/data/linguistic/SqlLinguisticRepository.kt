package com.mynasmah.mykamus.data.linguistic

import com.mynasmah.mykamus.core.text.ArabicNormalizer
import com.mynasmah.mykamus.core.text.ArabicNormalizer.Level
import com.mynasmah.mykamus.domain.linguistic.DataSource
import com.mynasmah.mykamus.domain.linguistic.DictionaryEntryMapping
import com.mynasmah.mykamus.domain.linguistic.Lemma
import com.mynasmah.mykamus.domain.linguistic.LicenseStatus
import com.mynasmah.mykamus.domain.linguistic.LinguisticRepository
import com.mynasmah.mykamus.domain.linguistic.LinguisticWriter
import com.mynasmah.mykamus.domain.linguistic.MappingType
import com.mynasmah.mykamus.domain.linguistic.Root
import com.mynasmah.mykamus.domain.linguistic.VerificationStatus
import com.mynasmah.mykamus.domain.linguistic.WordForm

/**
 * [LinguisticRepository] and [LinguisticWriter] over [SqlDatabase]. The search keys
 * (`*_normalized` columns) are computed here with [ArabicNormalizer], never by the database.
 */
class SqlLinguisticRepository(
        private val sql: SqlDatabase,
        private val clock: () -> Long = System::currentTimeMillis
) : LinguisticRepository, LinguisticWriter {

    // ------------------------------------------------------------------ read

    override fun schemaVersion(): Int = sql.query("PRAGMA user_version") { it.getInt(0) }.single()

    override fun dataSources(): List<DataSource> =
            sql.query("SELECT $SOURCE_COLUMNS FROM data_sources ORDER BY id", map = ::sourceOf)

    override fun rootByLetters(letters: String): Root? = findRoot(rootLetters(letters), includeRejected = false)

    override fun findLemmasByText(text: String): List<Lemma> {

        val key = ArabicNormalizer.normalize(text, Level.SEARCH)
        if (key.isEmpty()) return emptyList()

        val exactSpelling = ArabicNormalizer.normalize(text, Level.MINIMAL)

        return sql.query(
                "SELECT $LEMMA_COLUMNS FROM lemmas WHERE text_normalized = ? AND verification_status <> 'rejected' ORDER BY id",
                listOf(key), ::lemmaOf
        ).sortedBy { if (ArabicNormalizer.normalize(it.text, Level.MINIMAL) == exactSpelling) 0 else 1 } // stable
    }

    override fun findWordFormsByText(text: String): List<WordForm> {

        val key = ArabicNormalizer.normalize(text, Level.SEARCH)
        if (key.isEmpty()) return emptyList()

        val exactSpelling = ArabicNormalizer.normalize(text, Level.MINIMAL)

        return sql.query(
                "SELECT $FORM_COLUMNS FROM word_forms WHERE form_normalized = ? AND verification_status <> 'rejected' ORDER BY id",
                listOf(key), ::formOf
        ).sortedBy { if (ArabicNormalizer.normalize(it.form, Level.MINIMAL) == exactSpelling) 0 else 1 }
    }

    override fun mappingsForEntry(dictionaryEntryId: Int, includeRejected: Boolean): List<DictionaryEntryMapping> =
            sql.query(
                    "SELECT $MAPPING_COLUMNS FROM dictionary_entry_mapping WHERE dictionary_entry_id = ? " +
                            (if (includeRejected) "" else "AND verification_status <> 'rejected' ") +
                            "ORDER BY $TRUST_ORDER, COALESCE(confidence, 0.0) DESC, id",
                    listOf(dictionaryEntryId), ::mappingOf
            )

    override fun mappingsForLemma(lemmaId: Long, includeRejected: Boolean): List<DictionaryEntryMapping> =
            sql.query(
                    "SELECT $MAPPING_COLUMNS FROM dictionary_entry_mapping WHERE lemma_id = ? " +
                            (if (includeRejected) "" else "AND verification_status <> 'rejected' ") +
                            "ORDER BY $TRUST_ORDER, COALESCE(confidence, 0.0) DESC, id",
                    listOf(lemmaId), ::mappingOf
            )

    override fun lemmasForEntry(dictionaryEntryId: Int): List<Lemma> {

        // Most trustworthy mapping first; a lemma reached by two mappings is listed once.
        val lemmaIds = mappingsForEntry(dictionaryEntryId).map { it.lemmaId }.distinct()
        if (lemmaIds.isEmpty()) return emptyList()

        val byId = sql.query(
                "SELECT $LEMMA_COLUMNS FROM lemmas WHERE id IN (${lemmaIds.joinToString(",") { "?" }}) AND verification_status <> 'rejected'",
                lemmaIds, ::lemmaOf
        ).associateBy { it.id }

        return lemmaIds.mapNotNull { byId[it] }
    }

    // ----------------------------------------------------------------- write

    override fun addDataSource(
            code: String,
            name: String,
            version: String?,
            license: String?,
            licenseStatus: LicenseStatus,
            attribution: String?,
            url: String?,
            notes: String?
    ): DataSource {

        require(code.isNotBlank()) { "A data source needs a code" }
        require(name.isNotBlank()) { "A data source needs a name" }

        return sql.transaction {

            val exists = sql.query("SELECT 1 FROM data_sources WHERE code = ?", listOf(code)) { 1 }.isNotEmpty()
            require(!exists) { "A data source with code '$code' already exists" }

            val now = clock()

            val id = sql.insert(
                    "INSERT INTO data_sources (code, name, version, license, license_status, attribution, url, notes, created_at) " +
                            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    listOf(code, name, version, license, licenseStatus.code, attribution, url, notes, now)
            )

            DataSource(id, code, name, version, license, licenseStatus, attribution, url, notes, now)
        }
    }

    override fun addRoot(letters: String, sourceId: Long?, verification: VerificationStatus): Root {

        val clean = rootLetters(letters)
        require(clean.length >= 2) { "A root needs at least two letters: '$letters'" }

        return sql.transaction {

            findRoot(clean, includeRejected = true) ?: run {

                val now = clock()
                val key = ArabicNormalizer.normalize(clean, Level.SEARCH)

                val id = sql.insert(
                        "INSERT INTO roots (letters, letters_normalized, source_id, verification_status, created_at, updated_at) " +
                                "VALUES (?, ?, ?, ?, ?, ?)",
                        listOf(clean, key, sourceId, verification.code, now, now)
                )

                Root(id, clean, key, sourceId, verification, now, now)
            }
        }
    }

    override fun addLemma(
            text: String,
            rootId: Long?,
            partOfSpeech: String?,
            pattern: String?,
            sourceId: Long?,
            verification: VerificationStatus
    ): Lemma {

        val display = text.trim()
        val key = ArabicNormalizer.normalize(display, Level.SEARCH)
        require(key.isNotEmpty()) { "A lemma needs text with at least one letter" }

        val now = clock()

        val id = sql.insert(
                "INSERT INTO lemmas (root_id, text, text_normalized, part_of_speech, pattern, source_id, verification_status, created_at, updated_at) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                listOf(rootId, display, key, partOfSpeech, pattern, sourceId, verification.code, now, now)
        )

        return Lemma(id, rootId, display, key, partOfSpeech, pattern, sourceId, verification, now, now)
    }

    override fun addWordForm(
            lemmaId: Long,
            form: String,
            morphology: String?,
            sourceId: Long?,
            verification: VerificationStatus
    ): WordForm {

        val display = form.trim()
        val key = ArabicNormalizer.normalize(display, Level.SEARCH)
        require(key.isNotEmpty()) { "A word form needs text with at least one letter" }

        val now = clock()

        val id = sql.insert(
                "INSERT INTO word_forms (lemma_id, form, form_normalized, morphology, source_id, verification_status, created_at, updated_at) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                listOf(lemmaId, display, key, morphology, sourceId, verification.code, now, now)
        )

        return WordForm(id, lemmaId, display, key, morphology, sourceId, verification, now, now)
    }

    override fun saveMapping(
            dictionaryEntryId: Int,
            lemmaId: Long,
            type: MappingType,
            confidence: Double?,
            verification: VerificationStatus,
            sourceId: Long?
    ): DictionaryEntryMapping {

        require(dictionaryEntryId > 0) { "Dictionary entry ids start at 1: $dictionaryEntryId" }
        require(confidence == null || confidence in 0.0..1.0) { "Confidence must be between 0 and 1: $confidence" }

        return sql.transaction {

            val existing = sql.query(
                    "SELECT $MAPPING_COLUMNS FROM dictionary_entry_mapping WHERE dictionary_entry_id = ? AND lemma_id = ? AND mapping_type = ?",
                    listOf(dictionaryEntryId, lemmaId, type.code), ::mappingOf
            ).firstOrNull()

            val now = clock()

            when {
                existing == null -> {
                    val id = sql.insert(
                            "INSERT INTO dictionary_entry_mapping " +
                                    "(dictionary_entry_id, lemma_id, mapping_type, confidence, verification_status, source_id, created_at, updated_at) " +
                                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                            listOf(dictionaryEntryId, lemmaId, type.code, confidence, verification.code, sourceId, now, now)
                    )
                    DictionaryEntryMapping(id, dictionaryEntryId, lemmaId, type, confidence, verification, sourceId, now, now)
                }

                // A person's decision is never overwritten by automatic data.
                existing.verification.isHumanDecision && !verification.isHumanDecision -> existing

                else -> {
                    sql.execute(
                            "UPDATE dictionary_entry_mapping SET confidence = ?, verification_status = ?, source_id = ?, updated_at = ? WHERE id = ?",
                            listOf(confidence, verification.code, sourceId, now, existing.id)
                    )
                    existing.copy(confidence = confidence, verification = verification, sourceId = sourceId, updatedAt = now)
                }
            }
        }
    }

    override fun setMappingVerification(mappingId: Long, status: VerificationStatus) {

        val changed = sql.execute(
                "UPDATE dictionary_entry_mapping SET verification_status = ?, updated_at = ? WHERE id = ?",
                listOf(status.code, clock(), mappingId)
        )

        if (changed != 1) throw NoSuchElementException("No dictionary entry mapping with id $mappingId")
    }

    // --------------------------------------------------------------- helpers

    /** Root letters are stored without diacritics or spaces, hamza spellings preserved. */
    private fun rootLetters(letters: String) = ArabicNormalizer.normalize(letters, Level.MINIMAL).replace(" ", "")

    private fun findRoot(letters: String, includeRejected: Boolean): Root? =
            sql.query(
                    "SELECT $ROOT_COLUMNS FROM roots WHERE letters = ?" + if (includeRejected) "" else " AND verification_status <> 'rejected'",
                    listOf(letters), ::rootOf
            ).firstOrNull()

    private fun sourceOf(row: SqlRow) = DataSource(
            id = row.getLong(0), code = row.getString(1), name = row.getString(2),
            version = row.stringOrNull(3), license = row.stringOrNull(4),
            licenseStatus = LicenseStatus.fromCode(row.getString(5)),
            attribution = row.stringOrNull(6), url = row.stringOrNull(7), notes = row.stringOrNull(8),
            createdAt = row.getLong(9)
    )

    private fun rootOf(row: SqlRow) = Root(
            id = row.getLong(0), letters = row.getString(1), lettersNormalized = row.getString(2),
            sourceId = row.longOrNull(3), verification = VerificationStatus.fromCode(row.getString(4)),
            createdAt = row.getLong(5), updatedAt = row.getLong(6)
    )

    private fun lemmaOf(row: SqlRow) = Lemma(
            id = row.getLong(0), rootId = row.longOrNull(1), text = row.getString(2), textNormalized = row.getString(3),
            partOfSpeech = row.stringOrNull(4), pattern = row.stringOrNull(5), sourceId = row.longOrNull(6),
            verification = VerificationStatus.fromCode(row.getString(7)),
            createdAt = row.getLong(8), updatedAt = row.getLong(9)
    )

    private fun formOf(row: SqlRow) = WordForm(
            id = row.getLong(0), lemmaId = row.getLong(1), form = row.getString(2), formNormalized = row.getString(3),
            morphology = row.stringOrNull(4), sourceId = row.longOrNull(5),
            verification = VerificationStatus.fromCode(row.getString(6)),
            createdAt = row.getLong(7), updatedAt = row.getLong(8)
    )

    private fun mappingOf(row: SqlRow) = DictionaryEntryMapping(
            id = row.getLong(0), dictionaryEntryId = row.getInt(1), lemmaId = row.getLong(2),
            type = MappingType.fromCode(row.getString(3)), confidence = row.doubleOrNull(4),
            verification = VerificationStatus.fromCode(row.getString(5)), sourceId = row.longOrNull(6),
            createdAt = row.getLong(7), updatedAt = row.getLong(8)
    )

    private companion object {

        const val SOURCE_COLUMNS = "id, code, name, version, license, license_status, attribution, url, notes, created_at"
        const val ROOT_COLUMNS = "id, letters, letters_normalized, source_id, verification_status, created_at, updated_at"
        const val LEMMA_COLUMNS = "id, root_id, text, text_normalized, part_of_speech, pattern, source_id, verification_status, created_at, updated_at"
        const val FORM_COLUMNS = "id, lemma_id, form, form_normalized, morphology, source_id, verification_status, created_at, updated_at"
        const val MAPPING_COLUMNS = "id, dictionary_entry_id, lemma_id, mapping_type, confidence, verification_status, source_id, created_at, updated_at"

        /** Verified first, then automatic, then unverified. */
        const val TRUST_ORDER = "CASE verification_status WHEN 'verified' THEN 0 WHEN 'automatic' THEN 1 WHEN 'unverified' THEN 2 ELSE 3 END"
    }
}
