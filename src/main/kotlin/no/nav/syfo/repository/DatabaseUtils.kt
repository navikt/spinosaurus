package no.nav.syfo.repository

import java.sql.ResultSet
import java.sql.Timestamp

fun <T : Any> resultLoop(
    rs: ResultSet,
    readRow: (ResultSet) -> T,
): List<T> {
    val results = mutableListOf<T>()

    while (rs.next()) {
        results.add(readRow(rs))
    }

    return results
}

fun String.readString(rs: ResultSet): String = rs.getString(this)

fun String.readStringOrNull(rs: ResultSet): String? = rs.getString(this)

fun String.readInt(rs: ResultSet): Int = rs.getInt(this)

fun String.readBool(rs: ResultSet): Boolean = rs.getBoolean(this)

fun String.readTimestamp(rs: ResultSet): Timestamp = rs.getTimestamp(this)
