package com.mynasmah.mykamus.data.linguistic

import com.mynasmah.mykamus.core.text.ArabicNormalizer

/**
 * The schema of the linguistic database `mykamus_linguistic.db`, its version and its migrations.
 * Pure Kotlin on top of [SqlDatabase], so it is unit-tested on the JVM with the real SQLite.
 *
 * This database is separate from the original dictionary (`mykamus_6_0.db`), which is never
 * touched. [dictionary_entry_mapping] refers to `kamus.id` by value only: SQLite cannot enforce a
 * foreign key across database files, so that link is kept by the application (see DATABASE_DESIGN.md).
 *
 * The schema is created EMPTY. No linguistic content (roots, lemmas, patterns, rules) is bundled
 * with it; content arrives later, from reviewed datasets.
 */
object LinguisticSchema {

    const val FILE_NAME = "mykamus_linguistic.db"

    /** The schema version of this build. Also stored in `PRAGMA user_version` and in [schema_metadata]. */
    const val VERSION = 1

    const val META_SCHEMA_VERSION = "schema_version"
    const val META_NORMALIZER_VERSION = "arabic_normalizer_version"
    const val META_CREATED_AT = "created_at"

    private const val STATUS_CHECK = "CHECK (verification_status IN ('unverified','automatic','verified','rejected'))"

    /** Statements that create the complete schema of version 1, one statement each. */
    val CREATE_V1: List<String> = listOf(

            """
            CREATE TABLE schema_metadata (
                key   TEXT PRIMARY KEY NOT NULL,
                value TEXT NOT NULL
            )
            """,

            """
            CREATE TABLE data_sources (
                id             INTEGER PRIMARY KEY AUTOINCREMENT,
                code           TEXT    NOT NULL UNIQUE,
                name           TEXT    NOT NULL,
                version        TEXT,
                license        TEXT,
                license_status TEXT    NOT NULL DEFAULT 'unreviewed'
                               CHECK (license_status IN ('unreviewed','approved','rejected')),
                attribution    TEXT,
                url            TEXT,
                notes          TEXT,
                created_at     INTEGER NOT NULL
            )
            """,

            """
            CREATE TABLE roots (
                id                  INTEGER PRIMARY KEY AUTOINCREMENT,
                letters             TEXT    NOT NULL UNIQUE CHECK (length(letters) >= 2),
                letters_normalized  TEXT    NOT NULL,
                source_id           INTEGER REFERENCES data_sources(id) ON DELETE SET NULL,
                verification_status TEXT    NOT NULL DEFAULT 'unverified' $STATUS_CHECK,
                created_at          INTEGER NOT NULL,
                updated_at          INTEGER NOT NULL
            )
            """,
            "CREATE INDEX idx_roots_normalized ON roots (letters_normalized)",

            """
            CREATE TABLE lemmas (
                id                  INTEGER PRIMARY KEY AUTOINCREMENT,
                root_id             INTEGER REFERENCES roots(id) ON DELETE SET NULL,
                text                TEXT    NOT NULL CHECK (length(text) > 0),
                text_normalized     TEXT    NOT NULL CHECK (length(text_normalized) > 0),
                part_of_speech      TEXT,
                pattern             TEXT,
                source_id           INTEGER REFERENCES data_sources(id) ON DELETE SET NULL,
                verification_status TEXT    NOT NULL DEFAULT 'unverified' $STATUS_CHECK,
                created_at          INTEGER NOT NULL,
                updated_at          INTEGER NOT NULL
            )
            """,
            "CREATE INDEX idx_lemmas_normalized ON lemmas (text_normalized)",
            "CREATE INDEX idx_lemmas_root ON lemmas (root_id)",

            """
            CREATE TABLE word_forms (
                id                  INTEGER PRIMARY KEY AUTOINCREMENT,
                lemma_id            INTEGER NOT NULL REFERENCES lemmas(id) ON DELETE CASCADE,
                form                TEXT    NOT NULL CHECK (length(form) > 0),
                form_normalized     TEXT    NOT NULL CHECK (length(form_normalized) > 0),
                morphology          TEXT,
                source_id           INTEGER REFERENCES data_sources(id) ON DELETE SET NULL,
                verification_status TEXT    NOT NULL DEFAULT 'unverified' $STATUS_CHECK,
                created_at          INTEGER NOT NULL,
                updated_at          INTEGER NOT NULL
            )
            """,
            "CREATE INDEX idx_word_forms_normalized ON word_forms (form_normalized)",
            "CREATE INDEX idx_word_forms_lemma ON word_forms (lemma_id)",

            // dictionary_entry_id is kamus.id of mykamus_6_0.db. No foreign key: it is another database file.
            // The UNIQUE constraint also serves as the index for lookups by dictionary_entry_id.
            """
            CREATE TABLE dictionary_entry_mapping (
                id                  INTEGER PRIMARY KEY AUTOINCREMENT,
                dictionary_entry_id INTEGER NOT NULL CHECK (dictionary_entry_id > 0),
                lemma_id            INTEGER NOT NULL REFERENCES lemmas(id) ON DELETE CASCADE,
                mapping_type        TEXT    NOT NULL CHECK (mapping_type IN ('exact','variant','related')),
                confidence          REAL    CHECK (confidence IS NULL OR (confidence >= 0.0 AND confidence <= 1.0)),
                verification_status TEXT    NOT NULL DEFAULT 'unverified' $STATUS_CHECK,
                source_id           INTEGER REFERENCES data_sources(id) ON DELETE SET NULL,
                created_at          INTEGER NOT NULL,
                updated_at          INTEGER NOT NULL,
                UNIQUE (dictionary_entry_id, lemma_id, mapping_type)
            )
            """,
            "CREATE INDEX idx_mapping_lemma ON dictionary_entry_mapping (lemma_id)"

    ).map { it.trimIndent().trim() }

    /**
     * Migrations, keyed by the version they upgrade FROM: `MIGRATIONS[1]` takes version 1 to 2.
     * Empty while the schema is at version 1. Each migration must be additive and non-destructive,
     * and every new version needs a test that a migrated database equals a freshly created one.
     */
    val MIGRATIONS: Map<Int, (SqlDatabase) -> Unit> = emptyMap()

    /** Creates the current schema in a fresh, empty database and records its metadata. */
    fun create(sql: SqlDatabase, clock: () -> Long = System::currentTimeMillis) {

        sql.transaction {

            CREATE_V1.forEach { sql.execute(it) }

            setMeta(sql, META_SCHEMA_VERSION, VERSION.toString())
            setMeta(sql, META_NORMALIZER_VERSION, ArabicNormalizer.VERSION.toString())
            setMeta(sql, META_CREATED_AT, clock().toString())
        }
    }

    /**
     * Upgrades from version [from] to [to] in ONE transaction: if any step fails, nothing is changed.
     * @throws IllegalStateException when a step has no migration.
     */
    fun upgrade(sql: SqlDatabase, from: Int, to: Int, migrations: Map<Int, (SqlDatabase) -> Unit> = MIGRATIONS) {

        require(from < to) { "Not an upgrade: $from -> $to" }

        sql.transaction {

            for (version in from until to) {
                val step = migrations[version] ?: throw IllegalStateException("No migration from version $version to ${version + 1}")
                step(sql)
            }

            setMeta(sql, META_SCHEMA_VERSION, to.toString())
        }
    }

    /**
     * Brings a database to [VERSION] using `PRAGMA user_version` as the version marker: creates it
     * when it is new (0), upgrades an older one, leaves a current one alone, and refuses a NEWER one
     * (a downgrade would lose data). This is the path for tools and tests; on Android the
     * `SQLiteOpenHelper` calls [create] and [upgrade] itself and keeps `user_version`.
     */
    fun ensureCurrent(sql: SqlDatabase, clock: () -> Long = System::currentTimeMillis) {

        val current = sql.query("PRAGMA user_version") { it.getInt(0) }.single()

        when {
            current == 0 -> sql.transaction {
                create(sql, clock)
                sql.execute("PRAGMA user_version = $VERSION")
            }

            current < VERSION -> sql.transaction {
                upgrade(sql, current, VERSION)
                sql.execute("PRAGMA user_version = $VERSION")
            }

            current > VERSION -> throw IllegalStateException(
                    "The linguistic database is version $current but this build supports up to $VERSION"
            )
        }
    }

    fun meta(sql: SqlDatabase, key: String): String? =
            sql.query("SELECT value FROM schema_metadata WHERE key = ?", listOf(key)) { it.getString(0) }.firstOrNull()

    private fun setMeta(sql: SqlDatabase, key: String, value: String) {
        sql.execute("INSERT OR REPLACE INTO schema_metadata (key, value) VALUES (?, ?)", listOf(key, value))
    }
}
