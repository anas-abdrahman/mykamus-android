package com.mynasmah.mykamus.domain.linguistic

/**
 * Models of the linguistic database (`mykamus_linguistic.db`). Plain Kotlin: no Android, no SQL.
 *
 * Identifiers of linguistic rows are [Long] (database row ids). [dictionaryEntryId][DictionaryEntryMapping.dictionaryEntryId]
 * is the `kamus.id` of the original dictionary (`mykamus_6_0.db`), an [Int] like `Kamus.id`. The two
 * databases are linked by this application-level value only; there is no cross-database foreign key.
 */

/** How far a piece of linguistic data can be trusted. Stored as [code]. */
enum class VerificationStatus(val code: String) {

    /** Entered but never reviewed. */
    UNVERIFIED("unverified"),

    /** Produced by a rule, a heuristic or an assistant; not reviewed by a person. */
    AUTOMATIC("automatic"),

    /** Reviewed and accepted by a person. */
    VERIFIED("verified"),

    /** Reviewed and rejected by a person. Kept so that an import does not suggest it again. */
    REJECTED("rejected");

    /** A decision taken by a person: later automatic data must not overwrite it. */
    val isHumanDecision: Boolean get() = this == VERIFIED || this == REJECTED

    companion object {
        fun fromCode(code: String): VerificationStatus =
                entries.firstOrNull { it.code == code } ?: throw IllegalArgumentException("Unknown verification status: $code")
    }
}

/** The relation between a dictionary entry and a lemma. Stored as [code]. */
enum class MappingType(val code: String) {

    /** The entry's headword is this lemma. */
    EXACT("exact"),

    /** The entry is an inflected, derived or spelling variant of this lemma. */
    VARIANT("variant"),

    /** Related to the lemma (for example a derived noun of a verb) but not the same word. */
    RELATED("related");

    companion object {
        fun fromCode(code: String): MappingType =
                entries.firstOrNull { it.code == code } ?: throw IllegalArgumentException("Unknown mapping type: $code")
    }
}

/** Whether the licence of a dataset has been reviewed (a gating item before its data is shipped). */
enum class LicenseStatus(val code: String) {
    UNREVIEWED("unreviewed"),
    APPROVED("approved"),
    REJECTED("rejected");

    companion object {
        fun fromCode(code: String): LicenseStatus =
                entries.firstOrNull { it.code == code } ?: throw IllegalArgumentException("Unknown licence status: $code")
    }
}

/** Where a piece of data came from. Every imported row should point at one. */
data class DataSource(
        val id: Long,
        /** Short stable identifier, unique. */
        val code: String,
        val name: String,
        val version: String?,
        val license: String?,
        val licenseStatus: LicenseStatus,
        val attribution: String?,
        val url: String?,
        val notes: String?,
        val createdAt: Long
)

data class Root(
        val id: Long,
        /** The root letters without diacritics or spaces, hamza spellings preserved (e.g. `كتب`). */
        val letters: String,
        /** The search key of [letters]. */
        val lettersNormalized: String,
        val sourceId: Long?,
        val verification: VerificationStatus,
        val createdAt: Long,
        val updatedAt: Long
)

data class Lemma(
        val id: Long,
        /** Null for lemmas without a root (particles, loanwords) or whose root is not known. */
        val rootId: Long?,
        /** The lemma as it is displayed, vocalized when known. */
        val text: String,
        /** The search key of [text]. */
        val textNormalized: String,
        val partOfSpeech: String?,
        /** The morphological pattern (wazan), as a label. */
        val pattern: String?,
        val sourceId: Long?,
        val verification: VerificationStatus,
        val createdAt: Long,
        val updatedAt: Long
)

data class WordForm(
        val id: Long,
        val lemmaId: Long,
        val form: String,
        val formNormalized: String,
        /** Morphological features of this form, in a compact text notation defined by its data source. */
        val morphology: String?,
        val sourceId: Long?,
        val verification: VerificationStatus,
        val createdAt: Long,
        val updatedAt: Long
)

/**
 * Links one dictionary entry to one lemma. One entry may have several mappings (to different
 * lemmas, or to the same lemma with different [type]s), and one lemma may be mapped from several
 * entries. A lemma needs no mapping, and an entry needs none either.
 */
data class DictionaryEntryMapping(
        val id: Long,
        val dictionaryEntryId: Int,
        val lemmaId: Long,
        val type: MappingType,
        /** 0.0 to 1.0, or null when a confidence is not meaningful (for example a manual mapping). */
        val confidence: Double?,
        val verification: VerificationStatus,
        val sourceId: Long?,
        val createdAt: Long,
        val updatedAt: Long
)
