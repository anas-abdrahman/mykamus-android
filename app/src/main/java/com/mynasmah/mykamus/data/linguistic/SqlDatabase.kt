package com.mynasmah.mykamus.data.linguistic

/**
 * The few SQL operations the linguistic data layer needs, so that the same repository code runs on
 * Android (`SQLiteDatabase`, see [AndroidSqlDatabase]) and in JVM unit tests (sqlite-jdbc).
 *
 * Statements use `?` placeholders. Supported argument types: `null`, [Int], [Long], [Double], [String].
 */
interface SqlDatabase {

    /** Runs a query and maps every row. Arguments of a query must not be null. */
    fun <T> query(sql: String, args: List<Any?> = emptyList(), map: (SqlRow) -> T): List<T>

    /** Runs an INSERT, UPDATE, DELETE, DDL or PRAGMA statement; returns the number of rows changed. */
    fun execute(sql: String, args: List<Any?> = emptyList()): Int

    /** Runs an INSERT and returns the new row id. */
    fun insert(sql: String, args: List<Any?> = emptyList()): Long

    /** Runs [block] in a transaction: committed if it returns, rolled back if it throws. Calls may be nested. */
    fun <T> transaction(block: () -> T): T
}

/** One row of a query result. Column indexes start at 0. */
interface SqlRow {
    fun isNull(index: Int): Boolean
    fun getInt(index: Int): Int
    fun getLong(index: Int): Long
    fun getDouble(index: Int): Double
    fun getString(index: Int): String
}

fun SqlRow.longOrNull(index: Int): Long? = if (isNull(index)) null else getLong(index)

fun SqlRow.doubleOrNull(index: Int): Double? = if (isNull(index)) null else getDouble(index)

fun SqlRow.stringOrNull(index: Int): String? = if (isNull(index)) null else getString(index)
