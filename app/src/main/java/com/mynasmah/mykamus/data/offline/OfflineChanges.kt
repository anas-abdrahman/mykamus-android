package com.mynasmah.mykamus.data.offline

import com.mynasmah.mykamus.data.linguistic.SqlDatabase
import com.mynasmah.mykamus.data.online.Change

/** Applies the website's corrections to a copy of the offline dictionary. */
object OfflineChanges {

    /** How far the corrections of this copy go: 0 for the downloaded or bundled file as it was. */
    fun version(db: SqlDatabase): Long = db.query("PRAGMA user_version") { it.getLong(0) }.single()

    /** All or nothing: the changes, and the version they reach, are written in one transaction. */
    fun apply(db: SqlDatabase, changes: List<Change>, version: Long) {
        db.transaction {
            // The table has no index on id: without one each change would read all 79,016 rows.
            db.execute("CREATE INDEX IF NOT EXISTS kamus_id ON kamus(id)")
            for (change in changes) apply(db, change)
            db.execute("DROP INDEX kamus_id")
            db.execute("PRAGMA user_version = $version")
        }
    }

    private fun apply(db: SqlDatabase, change: Change) {

        if (change.hidden) {
            db.execute("DELETE FROM kamus WHERE id = ?", listOf(change.id))
            return
        }

        val arabicNow = db.query("SELECT COALESCE(arab_ori, ''), COALESCE(arab_des, '') FROM kamus WHERE id = ?", listOf(change.id)) {
            it.getString(0) to it.getString(1)
        }.firstOrNull()

        val fields = listOf(change.arabic, change.form, change.malay, change.english)

        if (arabicNow == null) {
            db.execute("INSERT INTO kamus (arab_ori, arab_des, melayu, english, arab_cari, id) VALUES (?, ?, ?, ?, ?, ?)",
                    fields + searchKey(change.arabic, change.form) + change.id)
            return
        }

        db.execute("UPDATE kamus SET arab_ori = ?, arab_des = ?, melayu = ?, english = ? WHERE id = ?", fields + change.id)

        // The search key is only rebuilt when the Arabic itself changed, so other corrections cannot change what is found.
        if (arabicNow != change.arabic to change.form) {
            db.execute("UPDATE kamus SET arab_cari = ? WHERE id = ?", listOf(searchKey(change.arabic, change.form), change.id))
        }
    }

    /** The `arab_cari` column the way the dictionary file spells it: no harakat, and a plain alef for alef with hamza. */
    fun searchKey(arabic: String, form: String): String =
            listOf(arabic, form).filter { it.isNotBlank() }.joinToString(" ")
                    .replace(HARAKAT, "")
                    .replace(HAMZA_ON_ALEF, "ا")
                    .trim()

    private val HARAKAT = Regex("[ً-ٰٟ]")
    private val HAMZA_ON_ALEF = Regex("[آأإ]")
}
