package no.nav.hag.spinosaurus.repository

import java.sql.ResultSet

fun <T : Any> ResultSet.mapRows(readRow: (ResultSet) -> T): List<T> {
    val results = mutableListOf<T>()

    while (next()) {
        results.add(readRow(this))
    }

    return results
}

fun String.readString(rs: ResultSet): String = rs.getString(this)
