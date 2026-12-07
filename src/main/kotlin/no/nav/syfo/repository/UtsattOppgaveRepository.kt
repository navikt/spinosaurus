package no.nav.syfo.repository

import no.nav.syfo.dto.Tilstand
import no.nav.syfo.dto.UtsattOppgaveEntitet
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.LocalDateTime
import java.util.UUID
import javax.sql.DataSource

interface UtsattOppgaveRepository {
    fun findByInntektsmeldingId(inntektsmeldingId: String): UtsattOppgaveEntitet?

    fun findUtsattOppgaveEntitetByTimeoutBeforeAndTilstandEquals(
        timeout: LocalDateTime,
        tilstand: Tilstand,
    ): List<UtsattOppgaveEntitet>

    fun opprett(uo: UtsattOppgaveEntitet): UtsattOppgaveEntitet

    fun oppdater(uo: UtsattOppgaveEntitet): UtsattOppgaveEntitet

    fun deleteAll()
}

class UtsattOppgaveRepositoryMockk : UtsattOppgaveRepository {
    private val mockrepo = mutableMapOf<String, UtsattOppgaveEntitet>()

    override fun findByInntektsmeldingId(inntektsmeldingId: String): UtsattOppgaveEntitet? = mockrepo[inntektsmeldingId]

    override fun findUtsattOppgaveEntitetByTimeoutBeforeAndTilstandEquals(
        timeout: LocalDateTime,
        tilstand: Tilstand,
    ): List<UtsattOppgaveEntitet> = mockrepo.values.filter { it.timeout < timeout && it.tilstand == tilstand }

    override fun opprett(uo: UtsattOppgaveEntitet): UtsattOppgaveEntitet {
        mockrepo[uo.inntektsmeldingId.toString()] = uo
        return uo
    }

    override fun oppdater(uo: UtsattOppgaveEntitet): UtsattOppgaveEntitet {
        mockrepo[uo.inntektsmeldingId.toString()] = uo
        return uo
    }

    override fun deleteAll() {
        mockrepo.clear()
    }
}

class UtsattOppgaveRepositoryImp(
    private val ds: DataSource,
) : UtsattOppgaveRepository {
    override fun findByInntektsmeldingId(inntektsmeldingId: String): UtsattOppgaveEntitet? {
        val findByInntektsmeldingId = "SELECT * FROM UTSATT_OPPGAVE WHERE INNTEKTSMELDING_ID = ?;"
        return ds.connection.use { connection ->
            connection
                .prepareStatement(findByInntektsmeldingId)
                .also { ps ->
                    ps.setString(1, inntektsmeldingId)
                }.executeQuery()
                .mapRows(ResultSet::lesRad)
                .firstOrNull()
        }
    }

    override fun findUtsattOppgaveEntitetByTimeoutBeforeAndTilstandEquals(
        timeout: LocalDateTime,
        tilstand: Tilstand,
    ): List<UtsattOppgaveEntitet> {
        val queryString = " SELECT * FROM UTSATT_OPPGAVE WHERE TIMEOUT < ? AND TILSTAND = ?;"
        return ds.connection.use { connection ->
            connection
                .prepareStatement(queryString)
                .also { ps ->
                    ps.setTimestamp(1, Timestamp.valueOf(timeout))
                    ps.setString(2, tilstand.name)
                }.executeQuery()
                .mapRows(ResultSet::lesRad)
        }
    }

    override fun opprett(uo: UtsattOppgaveEntitet): UtsattOppgaveEntitet {
        val insertStatement =
            """INSERT INTO UTSATT_OPPGAVE (INNTEKTSMELDING_ID, ARKIVREFERANSE, FNR, AKTOR_ID, JOURNALPOST_ID, TIMEOUT, TILSTAND, GOSYS_OPPGAVE_ID, OPPDATERT, SPEIL, UTBETALING_BRUKER)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        RETURNING *;
            """.trimMargin()

        return ds.connection.use { connection ->
            connection
                .prepareStatement(insertStatement)
                .also { ps ->
                    ps.setString(1, uo.inntektsmeldingId.toString())
                    ps.setString(2, uo.arkivreferanse)
                    ps.setString(3, uo.fnr)
                    ps.setString(4, uo.aktørId)
                    ps.setString(5, uo.journalpostId)
                    ps.setTimestamp(6, Timestamp.valueOf(uo.timeout))
                    ps.setString(7, uo.tilstand.name)
                    ps.setString(8, uo.gosysOppgaveId)
                    ps.setTimestamp(9, Timestamp.valueOf(uo.oppdatert ?: LocalDateTime.now()))
                    ps.setBoolean(10, uo.speil)
                    ps.setBoolean(11, uo.utbetalingBruker)
                }.executeQuery()
                .mapRows(ResultSet::lesRad)
                .first()
        }
    }

    override fun oppdater(uo: UtsattOppgaveEntitet): UtsattOppgaveEntitet {
        val updateStatement =
            """UPDATE UTSATT_OPPGAVE SET
                INNTEKTSMELDING_ID= ?,
                ARKIVREFERANSE =  ?,
                FNR =  ?,
                AKTOR_ID =  ?,
                JOURNALPOST_ID =  ?,
                TIMEOUT =  ?,
                TILSTAND =  ?,
                ENHET = ?,
                GOSYS_OPPGAVE_ID = ?,
                OPPDATERT = ?,
                SPEIL = ?,
                UTBETALING_BRUKER = ?
            WHERE OPPGAVE_ID = ?
            """.trimMargin()

        ds.connection.use { connection ->
            connection
                .prepareStatement(updateStatement)
                .also { ps ->
                    ps.setString(1, uo.inntektsmeldingId.toString())
                    ps.setString(2, uo.arkivreferanse)
                    ps.setString(3, uo.fnr)
                    ps.setString(4, uo.aktørId)
                    ps.setString(5, uo.journalpostId)
                    ps.setTimestamp(6, Timestamp.valueOf(uo.timeout))
                    ps.setString(7, uo.tilstand.name)
                    ps.setString(8, uo.enhet)
                    ps.setString(9, uo.gosysOppgaveId)
                    ps.setTimestamp(10, Timestamp.valueOf(uo.oppdatert ?: LocalDateTime.now()))
                    ps.setBoolean(11, uo.speil)
                    ps.setBoolean(12, uo.utbetalingBruker)
                    ps.setInt(13, uo.id)
                }.executeUpdate()
        }

        return uo
    }

    override fun deleteAll() {
        val deleteStatement = "DELETE FROM UTSATT_OPPGAVE;"
        ds.connection.use { connection ->
            connection
                .prepareStatement(deleteStatement)
                .executeUpdate()
        }
    }
}

private fun ResultSet.lesRad(): UtsattOppgaveEntitet =
    UtsattOppgaveEntitet(
        id = "oppgave_id".readInt(this),
        inntektsmeldingId = "inntektsmelding_id".readString(this).let(UUID::fromString),
        arkivreferanse = "arkivreferanse".readString(this),
        fnr = "fnr".readString(this),
        aktørId = "aktor_id".readString(this),
        journalpostId = "journalpost_id".readString(this),
        timeout = "timeout".readTimestamp(this).toLocalDateTime(),
        tilstand = "tilstand".readString(this).let(Tilstand::valueOf),
        enhet = "enhet".readString(this),
        gosysOppgaveId = "gosys_oppgave_id".readStringOrNull(this),
        oppdatert = null,
        speil = "speil".readBool(this),
        utbetalingBruker = "utbetaling_bruker".readBool(this),
    )
