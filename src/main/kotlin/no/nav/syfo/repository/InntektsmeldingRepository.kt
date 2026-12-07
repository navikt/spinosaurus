package no.nav.syfo.repository

import no.nav.helsearbeidsgiver.utils.wrapper.Fnr
import no.nav.syfo.dto.InntektsmeldingEntitet
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.LocalDateTime
import java.util.UUID
import javax.sql.DataSource

class InntektsmeldingRepository(
    private val ds: DataSource,
) {
    private object Statement {
        val insert =
            """
            INSERT INTO inntektsmelding (
                journalpost_id,
                orgnummer,
                behandlet,
                inntektsmelding_uuid,
                fnr,
                aktor_id,
                data,
                arbeidsgiver_privat
            )
            VALUES (?, ?, ?, ?, ?, ?, ?::jsonb, null)
            RETURNING *;
            """.trimIndent()

        val select =
            """
            SELECT *
            FROM inntektsmelding
            WHERE inntektsmelding_uuid = ANY(?);
            """.trimIndent()
    }

    fun lagreInntektsmelding(
        im: InntektsmeldingEntitet,
        journalpostId: String,
        orgnr: String,
        behandlet: LocalDateTime,
    ) {
        ds.connection.use { connection ->
            connection
                .prepareStatement(Statement.insert)
                .also { ps ->
                    ps.setString(1, journalpostId)
                    ps.setString(2, orgnr)
                    ps.setTimestamp(3, behandlet.let(Timestamp::valueOf))
                    ps.setString(4, im.inntektsmeldingId.toString())
                    ps.setString(5, im.fnr.toString())
                    ps.setString(6, im.aktoerId)
                    ps.setString(7, im.data)
                }.executeQuery()
        }
    }

    fun hentInntektsmeldinger(inntektsmeldingIder: Set<UUID>): List<InntektsmeldingEntitet> =
        if (inntektsmeldingIder.isEmpty()) {
            emptyList()
        } else {
            val inntektsmeldingIderArray = inntektsmeldingIder.map { it.toString() }.toTypedArray()

            ds.connection.use { connection ->
                connection
                    .prepareStatement(Statement.select)
                    .also { ps ->
                        ps.setArray(1, connection.createArrayOf("text", inntektsmeldingIderArray))
                    }.executeQuery()
                    .mapRows(ResultSet::lesRad)
            }
        }
}

private fun ResultSet.lesRad(): InntektsmeldingEntitet =
    InntektsmeldingEntitet(
        inntektsmeldingId = "inntektsmelding_uuid".readString(this).let(UUID::fromString),
        fnr = "fnr".readString(this).let(::Fnr),
        aktoerId = "aktor_id".readString(this),
        data = "data".readString(this),
    )
