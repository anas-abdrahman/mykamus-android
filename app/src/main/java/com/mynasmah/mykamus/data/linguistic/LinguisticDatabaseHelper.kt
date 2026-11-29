package com.mynasmah.mykamus.data.linguistic

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteOpenHelper
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Creates and versions `mykamus_linguistic.db` in the app's `databases/` directory. The file is
 * created lazily, the first time something asks for it, and starts EMPTY.
 *
 * Creation and upgrades run inside the transaction the helper already opens. A database from a
 * newer app version is refused instead of being downgraded.
 */
class LinguisticDatabaseHelper(context: Context, name: String? = LinguisticSchema.FILE_NAME) :
        SQLiteOpenHelper(context, name, null, LinguisticSchema.VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        // Foreign keys inside this database (lemma → root, mapping → lemma, ...) are off by default.
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) = LinguisticSchema.create(AndroidSqlDatabase { db })

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) =
            LinguisticSchema.upgrade(AndroidSqlDatabase { db }, oldVersion, newVersion)

    override fun onDowngrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        throw SQLiteException("The linguistic database is version $oldVersion but this build supports up to $newVersion")
    }
}

/** The app's single handle on the linguistic database. Opening is deferred until the first query. */
@Singleton
class LinguisticDatabase @Inject constructor(@ApplicationContext context: Context) {

    private val helper = LinguisticDatabaseHelper(context)

    val sql: SqlDatabase = AndroidSqlDatabase { helper.writableDatabase }
}
