package com.mynasmah.mykamus.data.linguistic

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteStatement

/**
 * [SqlDatabase] on top of Android's SQLite. [database] is called for every operation, so the
 * database can be opened lazily and its owner (a `SQLiteOpenHelper`) stays in charge of the connection.
 *
 * Not covered by the JVM unit tests (it needs the Android framework); see the Sprint 0 report.
 */
class AndroidSqlDatabase(private val database: () -> SQLiteDatabase) : SqlDatabase {

    override fun <T> query(sql: String, args: List<Any?>, map: (SqlRow) -> T): List<T> {

        // rawQuery binds every argument as text; SQLite converts it to the column's type when comparing.
        val textArgs = Array(args.size) { index ->
            requireNotNull(args[index]) { "Query argument $index is null" }.toString()
        }

        database().rawQuery(sql, textArgs).use { cursor ->

            val row = CursorRow(cursor)
            val rows = ArrayList<T>(cursor.count)

            while (cursor.moveToNext()) rows.add(map(row))

            return rows
        }
    }

    override fun execute(sql: String, args: List<Any?>): Int =
            database().compileStatement(sql).use { statement ->
                bind(statement, args)
                statement.executeUpdateDelete()
            }

    override fun insert(sql: String, args: List<Any?>): Long =
            database().compileStatement(sql).use { statement ->
                bind(statement, args)
                statement.executeInsert()
            }

    override fun <T> transaction(block: () -> T): T {

        val db = database()

        db.beginTransaction()

        try {
            val result = block()
            db.setTransactionSuccessful()
            return result
        } finally {
            db.endTransaction()
        }
    }

    private fun bind(statement: SQLiteStatement, args: List<Any?>) {

        args.forEachIndexed { index, value ->

            val position = index + 1

            when (value) {
                null -> statement.bindNull(position)
                is Int -> statement.bindLong(position, value.toLong())
                is Long -> statement.bindLong(position, value)
                is Double -> statement.bindDouble(position, value)
                is String -> statement.bindString(position, value)
                else -> throw IllegalArgumentException("Unsupported SQL argument type: ${value::class.java.name}")
            }
        }
    }

    private class CursorRow(private val cursor: Cursor) : SqlRow {
        override fun isNull(index: Int) = cursor.isNull(index)
        override fun getInt(index: Int) = cursor.getInt(index)
        override fun getLong(index: Int) = cursor.getLong(index)
        override fun getDouble(index: Int) = cursor.getDouble(index)
        override fun getString(index: Int): String = cursor.getString(index)
    }
}
