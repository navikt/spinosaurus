package no.nav.hag.spinosaurus.repository

import no.nav.helsearbeidsgiver.utils.log.logger
import no.nav.helsearbeidsgiver.utils.log.sikkerLogger
import no.nav.helsearbeidsgiver.utils.wrapper.Fnr
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.LocalDateTime
import java.util.UUID
import javax.sql.DataSource

class UtsattOppgaveRepository(
    private val ds: DataSource,
) {
    private val logger = logger()
    private val sikkerLogger = sikkerLogger()

    fun opprett(
        inntektsmeldingId: UUID,
        journalpostId: String,
        fnr: Fnr,
        aktoerId: String,
        timeout: LocalDateTime,
    ) {
        val insertStatement =
            """
            INSERT INTO utsatt_oppgave (
                inntektsmelding_id,
                journalpost_id,
                arkivreferanse,
                fnr,
                aktor_id,
                tilstand,
                timeout,
                gosys_oppgave_id,
                oppdatert
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?);
            """.trimMargin()

        ds.connection.use { connection ->
            connection
                .prepareStatement(insertStatement)
                .also { ps ->
                    ps.setString(1, inntektsmeldingId.toString())
                    ps.setString(2, journalpostId)
                    ps.setString(3, "im_$journalpostId")
                    ps.setString(4, fnr.verdi)
                    ps.setString(5, aktoerId)
                    ps.setString(6, Tilstand.Utsatt.name)
                    ps.setTimestamp(7, Timestamp.valueOf(timeout))
                    ps.setString(8, null)
                    ps.setTimestamp(9, LocalDateTime.now().let(Timestamp::valueOf))
                }.executeUpdate()
        }
    }

    fun oppdaterGosysId(
        inntektsmeldingId: UUID,
        gosysOppgaveId: Int,
        tilstand: Tilstand,
        gjelderSpeil: Boolean,
        gjelderUtbetalingBruker: Boolean,
    ) {
        val updateStatement =
            """
            UPDATE utsatt_oppgave
            SET gosys_oppgave_id = ?,
                tilstand = ?,
                speil = ?,
                utbetaling_bruker = ?,
                oppdatert = ?
            WHERE inntektsmelding_id = ?;
            """.trimMargin()

        ds.connection.use { connection ->
            connection
                .prepareStatement(updateStatement)
                .also { ps ->
                    ps.setString(1, gosysOppgaveId.toString())
                    ps.setString(2, tilstand.name)
                    ps.setBoolean(3, gjelderSpeil)
                    ps.setBoolean(4, gjelderUtbetalingBruker)
                    ps.setTimestamp(5, LocalDateTime.now().let(Timestamp::valueOf))
                    ps.setString(6, inntektsmeldingId.toString())
                }.executeUpdate()
        }
    }

    fun oppdaterTilstandForkastet(inntektsmeldingId: UUID) {
        val updateStatement =
            """
            UPDATE utsatt_oppgave
            SET tilstand = ?,
                oppdatert = ?
            WHERE inntektsmelding_id = ?;
            """.trimMargin()

        ds.connection.use { connection ->
            connection
                .prepareStatement(updateStatement)
                .also { ps ->
                    ps.setString(1, Tilstand.Forkastet.name)
                    ps.setTimestamp(2, LocalDateTime.now().let(Timestamp::valueOf))
                    ps.setString(3, inntektsmeldingId.toString())
                }.executeUpdate()
        }
    }

    fun oppdaterTimeout(
        inntektsmeldingId: UUID,
        timeout: LocalDateTime,
    ) {
        val updateStatement =
            """
            UPDATE utsatt_oppgave
            SET timeout = ?,
                oppdatert = ?
            WHERE inntektsmelding_id = ?;
            """.trimMargin()

        ds.connection.use { connection ->
            connection
                .prepareStatement(updateStatement)
                .also { ps ->
                    ps.setTimestamp(1, Timestamp.valueOf(timeout))
                    ps.setTimestamp(2, LocalDateTime.now().let(Timestamp::valueOf))
                    ps.setString(3, inntektsmeldingId.toString())
                }.executeUpdate()
        }
    }

    fun hentOppgave(inntektsmeldingId: UUID): UtsattOppgaveEntitet? {
        val hentStatement = "SELECT * FROM utsatt_oppgave WHERE inntektsmelding_id = ?;"
        return ds.connection
            .use { connection ->
                connection
                    .prepareStatement(hentStatement)
                    .also { ps ->
                        ps.setString(1, inntektsmeldingId.toString())
                    }.executeQuery()
                    .mapRows(ResultSet::lesRad)
            }.firstOrNull()
    }

    fun hentUtgaatteOppgaver(): List<UtsattOppgaveEntitet> {
        val hentUtgaatteStatement = "SELECT * FROM utsatt_oppgave WHERE timeout < ? AND tilstand = ? ORDER BY timeout;"
        return ds.connection
            .use { connection ->
                connection
                    .prepareStatement(hentUtgaatteStatement)
                    .also { ps ->
                        ps.setTimestamp(1, LocalDateTime.now().let(Timestamp::valueOf))
                        ps.setString(2, Tilstand.Utsatt.name)
                    }.executeQuery()
                    .mapRows(ResultSet::lesRad)
            }.also {
                val melding = "Fant ${it.size} utsatte oppgaver som har timet ut og vi skal opprette oppgave i Gosys."
                logger.info(melding)
                sikkerLogger.info(melding)
            }
    }
}

private fun ResultSet.lesRad(): UtsattOppgaveEntitet =
    UtsattOppgaveEntitet(
        inntektsmeldingId = "inntektsmelding_id".readString(this).let(UUID::fromString),
        journalpostId = "journalpost_id".readString(this),
        tilstand = "tilstand".readString(this).let(Tilstand::valueOf),
    )
