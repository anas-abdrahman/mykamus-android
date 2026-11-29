package com.mynasmah.mykamus.domain.linguistic

/**
 * Read access to the linguistic data. This is what features (word intelligence, sarf, text analyzer)
 * depend on. All calls block: run them off the main thread.
 *
 * Data a person rejected (roots, lemmas, word forms, mappings) is never returned by the read
 * functions. The only exception is the `includeRejected` option of the mapping lookups, for a
 * curation screen.
 */
interface LinguisticRepository {

    /** The schema version of the open database. */
    fun schemaVersion(): Int

    fun dataSources(): List<DataSource>

    fun rootByLetters(letters: String): Root?

    /**
     * Lemmas whose search key equals the search key of [text] (so harakat, alef/hamza and ya/ta
     * marbuta spelling differences do not matter). Lemmas whose spelling without diacritics is exactly
     * [text] come first.
     */
    fun findLemmasByText(text: String): List<Lemma>

    /** Word forms found the same way as [findLemmasByText]. */
    fun findWordFormsByText(text: String): List<WordForm>

    /** Mappings of a dictionary entry, most trustworthy first. Empty when the entry has none. */
    fun mappingsForEntry(dictionaryEntryId: Int, includeRejected: Boolean = false): List<DictionaryEntryMapping>

    /** The entries a lemma is mapped from. Empty when none maps to it. */
    fun mappingsForLemma(lemmaId: Long, includeRejected: Boolean = false): List<DictionaryEntryMapping>

    /** The lemmas of a dictionary entry, most trustworthy mapping first. Empty when the entry has no mapping. */
    fun lemmasForEntry(dictionaryEntryId: Int): List<Lemma>
}

/**
 * Write access, for import and curation tools. The app's screens do not use it.
 *
 * Rule: automatic data never overwrites a human decision. See [saveMapping].
 */
interface LinguisticWriter {

    /** @throws IllegalArgumentException when a source with the same [code] exists. */
    fun addDataSource(
            code: String,
            name: String,
            version: String? = null,
            license: String? = null,
            licenseStatus: LicenseStatus = LicenseStatus.UNREVIEWED,
            attribution: String? = null,
            url: String? = null,
            notes: String? = null
    ): DataSource

    /** Adds a root, or returns the existing one with the same letters. */
    fun addRoot(
            letters: String,
            sourceId: Long? = null,
            verification: VerificationStatus = VerificationStatus.UNVERIFIED
    ): Root

    fun addLemma(
            text: String,
            rootId: Long? = null,
            partOfSpeech: String? = null,
            pattern: String? = null,
            sourceId: Long? = null,
            verification: VerificationStatus = VerificationStatus.UNVERIFIED
    ): Lemma

    fun addWordForm(
            lemmaId: Long,
            form: String,
            morphology: String? = null,
            sourceId: Long? = null,
            verification: VerificationStatus = VerificationStatus.UNVERIFIED
    ): WordForm

    /**
     * Creates the mapping, or updates the existing one with the same entry, lemma and [type].
     *
     * An existing mapping that a person verified or rejected is returned unchanged when the new
     * [verification] is not a human decision itself: an import, a heuristic or an assistant can
     * never silently overwrite reviewed data.
     */
    fun saveMapping(
            dictionaryEntryId: Int,
            lemmaId: Long,
            type: MappingType,
            confidence: Double? = null,
            verification: VerificationStatus = VerificationStatus.UNVERIFIED,
            sourceId: Long? = null
    ): DictionaryEntryMapping

    /** An explicit curation action by a person: sets the status whatever it was. */
    fun setMappingVerification(mappingId: Long, status: VerificationStatus)
}
