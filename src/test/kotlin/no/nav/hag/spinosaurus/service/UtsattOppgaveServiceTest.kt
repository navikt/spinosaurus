package no.nav.hag.spinosaurus.service

import io.mockk.clearAllMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.nav.hag.spinosaurus.UtsattOppgaveTestData
import no.nav.hag.spinosaurus.domain.OppgaveResultat
import no.nav.hag.spinosaurus.isEqualNullSafe
import no.nav.hag.spinosaurus.mockInntektsmeldingSpino
import no.nav.hag.spinosaurus.repository.OppdateringstypeDTO
import no.nav.hag.spinosaurus.repository.Tilstand
import no.nav.hag.spinosaurus.repository.UtsattOppgaveDAO
import no.nav.hag.spinosaurus.repository.tilHandling
import no.nav.hag.spinosaurus.service.oppgave.OppgaveService
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.util.UUID
import kotlin.random.Random

class UtsattOppgaveServiceTest {
    val utsattOppgaveDAO: UtsattOppgaveDAO = mockk(relaxed = true)
    val oppgaveService: OppgaveService = mockk(relaxed = true)
    val behandlendeEnhetService: BehandlendeEnhetService = mockk(relaxed = true)
    val inntektsmeldingService: InntektsmeldingService = mockk(relaxed = true)

    val utsattOppgaveService =
        UtsattOppgaveService(
            utsattOppgaveDAO = utsattOppgaveDAO,
            oppgaveService = oppgaveService,
            behandlendeEnhetService = behandlendeEnhetService,
            inntektsmeldingService = inntektsmeldingService,
        )

    val oppgave = UtsattOppgaveTestData.oppgave
    val timeout = LocalDateTime.of(2023, 4, 6, 9, 0)

    @BeforeEach
    fun setup() {
        clearAllMocks()
        every { utsattOppgaveDAO.finn(any()) } returns oppgave
        coEvery { oppgaveService.opprettOppgave(any(), any(), any(), any()) } returns OppgaveResultat(Random.nextInt(), false, false)
        every { behandlendeEnhetService.gjelderUtland(any()) } returns false
        every { inntektsmeldingService.hentInntektsmelding(any()) } returns mockInntektsmeldingSpino()
    }

    @Test
    fun `Oppretter forsinket oppgave med timeout`() {
        utsattOppgaveService.opprett(oppgave)
        verify { utsattOppgaveDAO.opprett(oppgave) }
    }

    @Test
    fun `Lagrer utsatt oppgave med gjelder speil flagg og tilstand Opprettet for OpprettSpeilRelatert`() {
        val oppgaveOppdatering =
            OppgaveOppdatering(
                UUID.randomUUID(),
                OppdateringstypeDTO.OpprettSpeilRelatert.tilHandling(),
                timeout.plusDays(7),
                OppdateringstypeDTO.OpprettSpeilRelatert,
            )
        utsattOppgaveService.prosesser(oppgaveOppdatering)
        verify { utsattOppgaveDAO.oppdater(match { it.tilstand == Tilstand.Opprettet && it.speil && it.timeout.isEqual(timeout) }) }
        coVerify { oppgaveService.opprettOppgave(any(), any(), any(), any()) }
    }

    @Test
    fun `Lagrer utsatt oppgave med tilstand Opprettet for Opprett`() {
        val oppgaveOppdatering =
            OppgaveOppdatering(
                UUID.randomUUID(),
                OppdateringstypeDTO.Opprett.tilHandling(),
                timeout.plusDays(7),
                OppdateringstypeDTO.Opprett,
            )
        utsattOppgaveService.prosesser(oppgaveOppdatering)
        verify { utsattOppgaveDAO.oppdater(match { it.tilstand == Tilstand.Opprettet && !it.speil && it.timeout.isEqual(timeout) }) }
        coVerify { oppgaveService.opprettOppgave(any(), any(), any(), any()) }
    }

    @Test
    fun `Lagrer utsatt oppgave med ny timeout for utsettelse`() {
        val nyTimeout = timeout.plusDays(7)
        val oppgaveOppdatering =
            OppgaveOppdatering(
                UUID.randomUUID(),
                OppdateringstypeDTO.Utsett.tilHandling(),
                nyTimeout,
                OppdateringstypeDTO.Utsett,
            )
        utsattOppgaveService.prosesser(oppgaveOppdatering)
        verify {
            utsattOppgaveDAO.oppdater(
                match { it.tilstand == Tilstand.Utsatt && it.timeout.isEqual(nyTimeout) && !it.oppdatert.isEqualNullSafe(oppgave.oppdatert) },
            )
        }
        coVerify(exactly = 0) { oppgaveService.opprettOppgave(any(), any(), any(), any()) }
    }

    @Test
    fun `Lagrer utsatt oppgave med tilstand Forkastet ved Ferdigbehandlet`() {
        val oppgaveOppdatering =
            OppgaveOppdatering(
                UUID.randomUUID(),
                OppdateringstypeDTO.Ferdigbehandlet.tilHandling(),
                timeout.plusDays(7),
                OppdateringstypeDTO.Ferdigbehandlet,
            )
        utsattOppgaveService.prosesser(oppgaveOppdatering)
        verify {
            utsattOppgaveDAO.oppdater(
                match { it.tilstand == Tilstand.Forkastet && it.timeout.isEqual(timeout) && !it.oppdatert.isEqualNullSafe(oppgave.oppdatert) },
            )
        }
        coVerify(exactly = 0) { oppgaveService.opprettOppgave(any(), any(), any(), any()) }
    }

    @Test
    fun `Oppretter Ikke Oppgave hvis begrunnelseRedusert = IkkeFravaer hvis oppgave utsatt`() {
        every { inntektsmeldingService.hentInntektsmelding(any()) } returns UtsattOppgaveTestData.inntektsmeldingIkkeFravaer
        val oppgaveOppdatering =
            OppgaveOppdatering(
                UUID.randomUUID(),
                OppdateringstypeDTO.Opprett.tilHandling(),
                timeout.plusDays(7),
                OppdateringstypeDTO.Opprett,
            )
        utsattOppgaveService.prosesser(oppgaveOppdatering)
        verify { utsattOppgaveDAO.oppdater(match { it.tilstand == Tilstand.Forkastet && !it.oppdatert.isEqualNullSafe(oppgave.oppdatert) }) }
        coVerify(exactly = 0) { oppgaveService.opprettOppgave(any(), any(), any(), any()) }
    }

    @Test
    fun `Oppretter Ikke Oppgave hvis begrunnelseRedusert = IkkeFravaer og oppgave allerede forkastet`() {
        every { inntektsmeldingService.hentInntektsmelding(any()) } returns UtsattOppgaveTestData.inntektsmeldingIkkeFravaer
        val forkastetTidspunkt = LocalDateTime.of(2023, 4, 6, 9, 0)
        val forkastetOppgave = oppgave.copy(tilstand = Tilstand.Forkastet, oppdatert = forkastetTidspunkt)
        every { utsattOppgaveDAO.finn(any()) } returns forkastetOppgave
        val oppgaveOppdatering =
            OppgaveOppdatering(
                UUID.randomUUID(),
                OppdateringstypeDTO.Opprett.tilHandling(),
                timeout.plusDays(7),
                OppdateringstypeDTO.Opprett,
            )
        utsattOppgaveService.prosesser(oppgaveOppdatering)
        verify(exactly = 0) { utsattOppgaveDAO.oppdater(any()) }
        coVerify(exactly = 0) { oppgaveService.opprettOppgave(any(), any(), any(), any()) }
    }
}
