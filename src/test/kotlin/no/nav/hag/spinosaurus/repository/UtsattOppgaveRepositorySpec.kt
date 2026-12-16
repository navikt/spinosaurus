package no.nav.hag.spinosaurus.repository

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.date.shouldBeBefore
import io.kotest.matchers.ints.shouldBeLessThan
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import no.nav.hag.spinosaurus.mockAktoerId
import no.nav.hag.spinosaurus.mockUtsattOppgave
import no.nav.hag.spinosaurus.randomFourDigitNumber
import no.nav.helsearbeidsgiver.utils.test.wrapper.genererGyldig
import no.nav.helsearbeidsgiver.utils.wrapper.Fnr
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import java.sql.ResultSet
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.use

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class UtsattOppgaveRepositorySpec : WithPostgresContainer() {
    val repository = UtsattOppgaveRepository(dataSource)

    @BeforeEach
    fun setup() {
        deleteAll()
    }

    @Test
    fun `oppgave opprettes (med ID)`() {
        val oppgaveIder =
            opprettOppgaver(2)
                .map { forventetOppgave ->
                    val lagretOppgave = repository.hentOppgave(forventetOppgave.inntektsmeldingId).shouldNotBeNull()

                    lagretOppgave shouldBe forventetOppgave

                    hentId(forventetOppgave.inntektsmeldingId).shouldNotBeNull()
                }

        oppgaveIder[0] shouldBeLessThan oppgaveIder[1]
    }

    @Test
    fun `oppgave oppdateres med Gosys-ID`() {
        val oppgaver = opprettOppgaver(2, utgaatte = true) + opprettOppgaver(2, utgaatte = false)
        val inntektsmeldingIdMedGosysId = oppgaver.random().inntektsmeldingId

        val gosysOppgaveId = randomFourDigitNumber()

        repository.oppdaterGosysId(
            inntektsmeldingId = inntektsmeldingIdMedGosysId,
            gosysOppgaveId = gosysOppgaveId,
            tilstand = Tilstand.Opprettet,
            gjelderSpeil = true,
            gjelderUtbetalingBruker = true,
        )

        oppgaver.map { it.inntektsmeldingId }.forEach {
            val lagretOppgave = repository.hentOppgave(it).shouldNotBeNull()
            val lagretGosysId = hentGosysId(it)
            if (it == inntektsmeldingIdMedGosysId) {
                lagretOppgave.tilstand shouldBe Tilstand.Opprettet
                lagretGosysId shouldBe gosysOppgaveId.toString()
            } else {
                lagretOppgave.tilstand shouldBe Tilstand.Utsatt
                lagretGosysId.shouldBeNull()
            }
        }
    }

    @Test
    fun `oppgave oppdateres med tilstand 'Forkastet'`() {
        val oppgaver = opprettOppgaver(2, utgaatte = true) + opprettOppgaver(2, utgaatte = false)
        val inntektsmeldingIdMedTilstandForkastet = oppgaver.random().inntektsmeldingId

        repository.oppdaterTilstandForkastet(
            inntektsmeldingId = inntektsmeldingIdMedTilstandForkastet,
        )

        oppgaver.map { it.inntektsmeldingId }.forEach {
            val lagretOppgave = repository.hentOppgave(it).shouldNotBeNull()
            if (it == inntektsmeldingIdMedTilstandForkastet) {
                lagretOppgave.tilstand shouldBe Tilstand.Forkastet
            } else {
                lagretOppgave.tilstand shouldBe Tilstand.Utsatt
            }
        }
    }

    @Test
    fun `oppgave oppdateres med ny timeout`() {
        val oppgaver = opprettOppgaver(2, utgaatte = true) + opprettOppgaver(2, utgaatte = false)
        val inntektsmeldingIdMedNyTimeout = oppgaver.random().inntektsmeldingId

        val nyTimeout = LocalDateTime.now().plusDays(1).truncatedTo(ChronoUnit.MICROS)

        repository.oppdaterTimeout(
            inntektsmeldingId = inntektsmeldingIdMedNyTimeout,
            timeout = nyTimeout,
        )

        oppgaver.map { it.inntektsmeldingId }.forEach {
            val lagretTimeout = hentTimeout(it).shouldNotBeNull()
            if (it == inntektsmeldingIdMedNyTimeout) {
                lagretTimeout shouldBe nyTimeout
            } else {
                lagretTimeout shouldBeBefore nyTimeout
            }
        }
    }

    @Test
    fun `hent enkelt oppgave`() {
        opprettOppgaver(2, utgaatte = true)
        val (forventetOppgave, _) = opprettOppgaver(2, utgaatte = false)

        repository.hentOppgave(forventetOppgave.inntektsmeldingId) shouldBe forventetOppgave
    }

    @Test
    fun `henter _ikke_ oppgave når ingen finnes`() {
        opprettOppgaver(1, utgaatte = true)
        opprettOppgaver(1, utgaatte = false)
        repository.hentOppgave(UUID.randomUUID()).shouldBeNull()
    }

    @Test
    fun `henter utgåtte oppgaver`() {
        val forventedeOppgaver = opprettOppgaver(3, utgaatte = true).reversed()
        repository.hentUtgaatteOppgaver() shouldContainExactly forventedeOppgaver
    }

    @Test
    fun `henter _ikke_ oppgave med timeout i fremtiden som utgått oppgave`() {
        opprettOppgaver(2)
        repository.hentUtgaatteOppgaver().shouldBeEmpty()
    }

    @Test
    fun `henter kun utgåtte oppgaver med korrekt status`() {
        opprettOppgaver(1, utgaatte = false)
        val utgatteOppgaver = opprettOppgaver(4, utgaatte = true)

        utgatteOppgaver
            .zip(
                listOf(
                    Tilstand.Forkastet,
                    Tilstand.Opprettet,
                    Tilstand.OpprettetTimeout,
                ),
            ).forEach { (oppgave, tilstand) ->
                oppdaterTilstand(oppgave.inntektsmeldingId, tilstand)
            }

        repository.hentUtgaatteOppgaver() shouldHaveSize 1
    }

    private fun opprettOppgaver(
        antall: Int,
        utgaatte: Boolean = false,
    ): List<UtsattOppgaveEntitet> =
        List(antall) { mockUtsattOppgave() }
            .onEachIndexed { index, oppgave ->
                repository.opprett(
                    inntektsmeldingId = oppgave.inntektsmeldingId,
                    journalpostId = oppgave.journalpostId,
                    fnr = Fnr.genererGyldig(),
                    aktoerId = mockAktoerId(),
                    timeout =
                        LocalDateTime.now().let {
                            val hoursOffset = 1 + index.toLong()
                            if (utgaatte) it.minusHours(hoursOffset) else it.plusHours(hoursOffset)
                        },
                )
            }

    private fun oppdaterTilstand(
        inntektsmeldingId: UUID,
        tilstand: Tilstand,
    ) {
        val updateStatement =
            """
            UPDATE utsatt_oppgave
            SET tilstand = ?
            WHERE inntektsmelding_id = ?;
            """.trimMargin()

        dataSource.connection.use { connection ->
            connection
                .prepareStatement(updateStatement)
                .also { ps ->
                    ps.setString(1, tilstand.name)
                    ps.setString(2, inntektsmeldingId.toString())
                }.executeUpdate()
        }
    }

    private fun hentId(inntektsmeldingId: UUID): Int? =
        hentKolonne(inntektsmeldingId) {
            it.getInt("oppgave_id")
        }

    private fun hentGosysId(inntektsmeldingId: UUID): String? =
        hentKolonne(inntektsmeldingId) {
            it.getString("gosys_oppgave_id")
        }

    private fun hentTimeout(inntektsmeldingId: UUID): LocalDateTime? =
        hentKolonne(inntektsmeldingId) {
            it.getTimestamp("timeout").toLocalDateTime()
        }

    private fun <T : Any> hentKolonne(
        inntektsmeldingId: UUID,
        lesRad: (ResultSet) -> T,
    ): T? {
        val hentStatement =
            """
            SELECT *
            FROM utsatt_oppgave
            WHERE inntektsmelding_id = ?;
            """.trimIndent()

        return dataSource.connection
            .use { connection ->
                connection
                    .prepareStatement(hentStatement)
                    .also { ps ->
                        ps.setString(1, inntektsmeldingId.toString())
                    }.executeQuery()
                    .mapRows { lesRad(it) }
            }.firstOrNull()
    }

    private fun deleteAll() {
        val deleteStatement = "DELETE FROM utsatt_oppgave;"
        dataSource.connection.use {
            it.prepareStatement(deleteStatement).executeUpdate()
        }
    }
}
