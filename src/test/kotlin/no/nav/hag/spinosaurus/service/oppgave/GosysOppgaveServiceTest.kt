package no.nav.hag.spinosaurus.service.oppgave

import io.kotest.assertions.throwables.shouldThrowExactly
import io.kotest.matchers.nulls.shouldNotBeNull
import io.mockk.clearAllMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import no.nav.hag.spinosaurus.domain.BehandlingsKategori
import no.nav.hag.spinosaurus.domain.GosysOppgaveResultat
import no.nav.hag.spinosaurus.mockInntektsmeldingSpino
import no.nav.hag.spinosaurus.mockUtsattOppgave
import no.nav.helsearbeidsgiver.oppgave.OppgaveClient
import no.nav.helsearbeidsgiver.oppgave.domain.Behandlingstema
import no.nav.helsearbeidsgiver.oppgave.domain.Behandlingstype
import no.nav.helsearbeidsgiver.oppgave.domain.Oppgave
import no.nav.helsearbeidsgiver.oppgave.domain.OppgaveListeResponse
import no.nav.helsearbeidsgiver.oppgave.domain.Oppgavetype
import no.nav.helsearbeidsgiver.oppgave.domain.OpprettOppgaveRequest
import no.nav.helsearbeidsgiver.oppgave.domain.OpprettOppgaveResponse
import no.nav.helsearbeidsgiver.oppgave.domain.Prioritet
import no.nav.helsearbeidsgiver.oppgave.exception.OpprettOppgaveFeiletException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.LocalDate

class GosysOppgaveServiceTest {
    val oppgaveClient = mockk<OppgaveClient>()
    val gosysOppgaveService = GosysOppgaveService(oppgaveClient)

    @BeforeEach
    fun setUp() {
        clearAllMocks()
    }

    @Test
    fun `skal ikke opprette oppgave dersom oppgave finnes fra før`() {
        val behandlingsKategori = BehandlingsKategori.UTLAND
        val oppgave = mockUtsattOppgave()
        val im = mockInntektsmeldingSpino()

        coEvery { oppgaveClient.hentOppgaver(any()) } returns
            OppgaveListeResponse(
                1,
                listOf(
                    Oppgave(
                        id = 1,
                        oppgavetype = Oppgavetype.INNTEKTSMELDING,
                        prioritet = Prioritet.NORM.name,
                        aktivDato = LocalDate.now(),
                    ),
                ),
            )

        val result =
            runBlocking {
                gosysOppgaveService.opprettOppgave(
                    journalpostId = oppgave.journalpostId,
                    aktoerId = im.aktorId,
                    behandlingsKategori = behandlingsKategori,
                    inntektsmelding = im,
                )
            }

        coVerify(exactly = 0) {
            oppgaveClient.opprettOppgave(any<OpprettOppgaveRequest>())
        }

        result.shouldNotBeNull()
        assertEquals(1, result.oppgaveId)
        assertFalse(result.utbetalingBruker)
        assertTrue(result.duplikat)
    }

    @Test
    fun `kaster exception når oppretteOppgave feiler`() {
        val oppgave = mockUtsattOppgave()
        val im = mockInntektsmeldingSpino()
        val behandlingsKategori = BehandlingsKategori.REFUSJON_MED_DATO
        coEvery { oppgaveClient.hentOppgaver(any()) } returns OppgaveListeResponse(0, emptyList())
        coEvery {
            oppgaveClient.opprettOppgave(
                any(),
            )
        } throws OpprettOppgaveFeiletException(Exception("Feil ved oppretting av oppgave"))

        shouldThrowExactly<OpprettOppgaveFeiletException> {
            runBlocking {
                gosysOppgaveService.opprettOppgave(
                    journalpostId = oppgave.journalpostId,
                    aktoerId = im.aktorId,
                    behandlingsKategori = behandlingsKategori,
                    inntektsmelding = im,
                )
            }
        }
    }

    @Test
    fun `Skal opprette oppgave med riktig behandlingstema og behandlingsType og utbetaling til bruker SPEIL`() {
        val behandlingsKategori = BehandlingsKategori.SPEIL_RELATERT
        val result = mockAndRunOpprettOppgave(behandlingsKategori)

        coVerify { oppgaveClient.opprettOppgave(match { it.behandlingstema == Behandlingstema.SPEIL }) }
        coVerify { oppgaveClient.opprettOppgave(match { it.behandlingstype == null }) }
        coVerify { oppgaveClient.opprettOppgave(match { it.oppgavetype == Oppgavetype.INNTEKTSMELDING }) }

        assertNotNull(result)
        assertEquals(1, result.oppgaveId)
        assertEquals(false, result.utbetalingBruker)
    }

    @Test
    fun `Skal opprette oppgave med riktig behandlingstema og behandlingsType og utbetaling til bruker  BESTRIDER_SYKEMELDING`() {
        val behandlingsKategori = BehandlingsKategori.BESTRIDER_SYKEMELDING

        val result = mockAndRunOpprettOppgave(behandlingsKategori)
        coVerify { oppgaveClient.opprettOppgave(match { it.behandlingstema == Behandlingstema.BESTRIDER_SYKEMELDING }) }
        coVerify { oppgaveClient.opprettOppgave(match { it.behandlingstype == null }) }
        coVerify { oppgaveClient.opprettOppgave(match { it.oppgavetype == Oppgavetype.INNTEKTSMELDING }) }

        assertNotNull(result)
        assertEquals(1, result.oppgaveId)
        assertFalse(result.utbetalingBruker)
    }

    @Test
    fun `Skal opprette oppgave med riktig behandlingstema og behandlingsType og utbetaling til bruker UTLAND`() {
        val behandlingsKategori = BehandlingsKategori.UTLAND

        val result = mockAndRunOpprettOppgave(behandlingsKategori)

        coVerify { oppgaveClient.opprettOppgave(match { it.behandlingstema == null }) }
        coVerify { oppgaveClient.opprettOppgave(match { it.behandlingstype == Behandlingstype.UTLAND }) }
        coVerify { oppgaveClient.opprettOppgave(match { it.oppgavetype == Oppgavetype.INNTEKTSMELDING }) }

        assertNotNull(result)
        assertEquals(1, result.oppgaveId)
        assertFalse(result.utbetalingBruker)
    }

    @Test
    fun `Skal opprette oppgave med riktig behandlingstema og behandlingsType og utbetaling til bruker REFUSJON_UTEN_DATO`() {
        val behandlingsKategori = BehandlingsKategori.REFUSJON_UTEN_DATO

        val result = mockAndRunOpprettOppgave(behandlingsKategori)

        coVerify { oppgaveClient.opprettOppgave(match { it.behandlingstema == Behandlingstema.NORMAL }) }
        coVerify { oppgaveClient.opprettOppgave(match { it.behandlingstype == null }) }
        coVerify { oppgaveClient.opprettOppgave(match { it.oppgavetype == Oppgavetype.INNTEKTSMELDING }) }
        assertNotNull(result)
        assertEquals(1, result.oppgaveId)
        assertFalse(result.utbetalingBruker)
    }

    @Test
    fun `Skal opprette oppgave med riktig behandlingstema og behandlingsType og utbetaling til bruker IKKE_FRAVAER`() {
        val behandlingsKategori = BehandlingsKategori.REFUSJON_UTEN_DATO

        val result = mockAndRunOpprettOppgave(behandlingsKategori)

        coVerify { oppgaveClient.opprettOppgave(match { it.behandlingstema == Behandlingstema.NORMAL }) }
        coVerify { oppgaveClient.opprettOppgave(match { it.behandlingstype == null }) }
        coVerify { oppgaveClient.opprettOppgave(match { it.oppgavetype == Oppgavetype.INNTEKTSMELDING }) }

        assertNotNull(result)
        assertEquals(1, result.oppgaveId)
        assertFalse(result.utbetalingBruker)
    }

    @Test
    fun `Skal opprette oppgave med riktig behandlingstema og behandlingsType og utbetaling til bruker IKKE_REFUSJON `() {
        val behandlingsKategori = BehandlingsKategori.IKKE_REFUSJON
        assertBehandlingsTemaUtbetalingTilBruker(behandlingsKategori)
    }

    @Test
    fun `Skal opprette oppgave med riktig behandlingstema og behandlingsType og utbetaling til bruker REFUSJON_MED_DATO `() {
        val behandlingsKategori = BehandlingsKategori.REFUSJON_MED_DATO
        assertBehandlingsTemaUtbetalingTilBruker(behandlingsKategori)
    }

    @Test
    fun `Skal opprette oppgave med riktig behandlingstema og behandlingsType og utbetaling til bruker REFUSJON_LITEN_LØNN `() {
        val behandlingsKategori = BehandlingsKategori.REFUSJON_LITEN_LOENN
        assertBehandlingsTemaUtbetalingTilBruker(behandlingsKategori)
    }

    private fun GosysOppgaveServiceTest.assertBehandlingsTemaUtbetalingTilBruker(behandlingsKategori: BehandlingsKategori) {
        val result = mockAndRunOpprettOppgave(behandlingsKategori)

        coVerify { oppgaveClient.opprettOppgave(match { it.behandlingstema == Behandlingstema.UTBETALING_TIL_BRUKER }) }
        coVerify { oppgaveClient.opprettOppgave(match { it.behandlingstype == null }) }
        coVerify { oppgaveClient.opprettOppgave(match { it.oppgavetype == Oppgavetype.INNTEKTSMELDING }) }

        assertNotNull(result)
        assertEquals(1, result.oppgaveId)
        assertTrue(result.utbetalingBruker)
    }

    private fun mockAndRunOpprettOppgave(behandlingsKategori: BehandlingsKategori): GosysOppgaveResultat {
        val oppgave = mockUtsattOppgave()
        val im = mockInntektsmeldingSpino()

        coEvery { oppgaveClient.hentOppgaver(any()) } returns OppgaveListeResponse(0, emptyList())
        coEvery { oppgaveClient.opprettOppgave(any<OpprettOppgaveRequest>()) } returns OpprettOppgaveResponse(1)

        return runBlocking {
            gosysOppgaveService.opprettOppgave(
                journalpostId = oppgave.journalpostId,
                aktoerId = im.aktorId,
                behandlingsKategori = behandlingsKategori,
                inntektsmelding = im,
            )
        }.shouldNotBeNull()
    }
}
