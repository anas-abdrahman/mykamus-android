package com.mynasmah.mykamus.testing

import com.mynasmah.mykamus.data.linguistic.SqlDatabase
import com.mynasmah.mykamus.data.linguistic.SqlRow
import java.sql.Connection
import java.sql.DriverManager
import java.sql.PreparedStatement
import java.sql.ResultSet

/**
 * [SqlDatabase] on sqlite-jdbc, so the linguistic data layer runs on the JVM against the real SQLite
 * engine. Foreign keys are switched on, as the Android helper does in `onConfigure`.
 */
open class JdbcSqlDatabase(val connection: Connection) : SqlDatabase {

    private var depth = 0

    override fun <T> query(sql: String, args: List<Any?>, map: (SqlRow) -> T): List<T> =
            connection.prepareStatement(sql).use { statement ->
                bind(statement, args)
                statement.executeQuery().use { results ->
                    val row = ResultSetRow(results)
                    val out = ArrayList<T>()
                    while (results.next()) out.add(map(row))
                    out
                }
            }

    override fun execute(sql: String, args: List<Any?>): Int =
            connection.prepareStatement(sql).use { statement ->
                bind(statement, args)
                statement.executeUpdate()
            }

    override fun insert(sql: String, args: List<Any?>): Long {
        execute(sql, args)
        return query("SELECT last_insert_rowid()") { it.getLong(0) }.single()
    }

    override fun <T> transaction(block: () -> T): T {

        if (depth == 0) connection.autoCommit = false
        depth++

        try {
            val result = block()
            depth--
            if (depth == 0) {
                connection.commit()
                connection.autoCommit = true
            }
            return result
        } catch (t: Throwable) {
            depth--
            // A failure anywhere rolls the whole outermost transaction back.
            if (depth == 0) {
                connection.rollback()
                connection.autoCommit = true
            }
            throw t
        }
    }

    private fun bind(statement: PreparedStatement, args: List<Any?>) {
        args.forEachIndexed { index, value -> statement.setObject(index + 1, value) }
    }

    private class ResultSetRow(private val results: ResultSet) : SqlRow {
        override fun isNull(index: Int): Boolean { results.getObject(index + 1); return results.wasNull() }
        override fun getInt(index: Int) = results.getInt(index + 1)
        override fun getLong(index: Int) = results.getLong(index + 1)
        override fun getDouble(index: Int) = results.getDouble(index + 1)
        override fun getString(index: Int): String = results.getString(index + 1)
    }

    companion object {

        /** A new, empty in-memory database (one connection = one database). */
        fun inMemory(): JdbcSqlDatabase = open("jdbc:sqlite::memory:")

        fun file(path: String): JdbcSqlDatabase = open("jdbc:sqlite:$path")

        private fun open(url: String): JdbcSqlDatabase {
            val connection = DriverManager.getConnection(url)
            connection.createStatement().use { it.execute("PRAGMA foreign_keys = ON") }
            return JdbcSqlDatabase(connection)
        }
    }
}

/** Fails the n-th statement it is asked to run, to prove that a transaction leaves nothing behind. */
class FailingJdbcSqlDatabase(connection: Connection, private val failOnStatement: Int) : JdbcSqlDatabase(connection) {

    private var executed = 0

    override fun execute(sql: String, args: List<Any?>): Int {
        if (++executed == failOnStatement) throw IllegalStateException("Injected failure on statement $executed: $sql")
        return super.execute(sql, args)
    }
}
