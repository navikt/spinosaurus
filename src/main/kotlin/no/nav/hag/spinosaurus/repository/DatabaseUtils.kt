package no.nav.hag.spinosaurus.repository

import java.sql.ResultSet
import java.sql.Timestamp

fun <T : Any> ResultSet.mapRows(readRow: (ResultSet) -> T): List<T> {
    val results = mutableListOf<T>()

    while (next()) {
        results.add(readRow(this))
    }

    return results
}

fun String.readString(rs: ResultSet): String = rs.getString(this)

fun String.readStringOrNull(rs: ResultSet): String? = rs.getString(this)

fun String.readInt(rs: ResultSet): Int = rs.getInt(this)

fun String.readBool(rs: ResultSet): Boolean = rs.getBoolean(this)

fun String.readTimestamp(rs: ResultSet): Timestamp = rs.getTimestamp(this)
