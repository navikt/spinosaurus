package no.nav.hag.spinosaurus.recurring

import io.mockk.clearAllMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.nav.hag.spinosaurus.UtsattOppgaveTestData
import no.nav.hag.spinosaurus.domain.OppgaveResultat
import no.nav.hag.spinosaurus.mockInntektsmeldingSpino
import no.nav.hag.spinosaurus.repository.Tilstand
import no.nav.hag.spinosaurus.repository.UtsattOppgaveRepository
import no.nav.hag.spinosaurus.service.BehandlendeEnhetService
import no.nav.hag.spinosaurus.service.InntektsmeldingService
import no.nav.hag.spinosaurus.service.oppgave.OppgaveService
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.random.Random

class UtgaattOppgaveJobbTest {
    val utsattOppgaveRepo: UtsattOppgaveRepository = mockk(relaxed = true)
    val oppgaveService: OppgaveService = mockk(relaxed = true)
    val behandlendeEnhetService: BehandlendeEnhetService = mockk(relaxed = true)
    val inntektsmeldingService: InntektsmeldingService = mockk(relaxed = true)

    val utgaattOppgaveJobb =
        UtgaattOppgaveJobb(
            utsattOppgaveRepo = utsattOppgaveRepo,
            oppgaveService = oppgaveService,
            behandlendeEnhetService = behandlendeEnhetService,
            inntektsmeldingService = inntektsmeldingService,
            isPodLeader = { true },
        )

    val oppgave = UtsattOppgaveTestData.oppgave

    @BeforeEach
    fun setup() {
        clearAllMocks()
        every { utsattOppgaveRepo.hentUtgaatteOppgaver() } returns listOf(oppgave)
        coEvery { oppgaveService.opprettOppgave(any(), any(), any(), any()) } returns OppgaveResultat(Random.nextInt(), false, false)
        every { behandlendeEnhetService.gjelderUtland(any()) } returns false
        every { inntektsmeldingService.hentInntektsmelding(any()) } returns mockInntektsmeldingSpino()
    }

    @Test
    fun `Oppretter oppgave ved timout og lagrer tilstand OpprettetTimeout`() {
        utgaattOppgaveJobb.doJob()
        verify {
            utsattOppgaveRepo.oppdaterGosysId(oppgave.inntektsmeldingId, any(), Tilstand.OpprettetTimeout, false, any())
        }
        coVerify { oppgaveService.opprettOppgave(any(), any(), any(), any()) }
    }

    @Test
    fun `Oppretter ikke oppgave ved timeout hvis begrunnelseRedusert = IkkeFravaer`() {
        every { inntektsmeldingService.hentInntektsmelding(any()) } returns UtsattOppgaveTestData.inntektsmeldingIkkeFravaer
        utgaattOppgaveJobb.doJob()
        verify { utsattOppgaveRepo.oppdaterTilstandForkastet(oppgave.inntektsmeldingId) }
        coVerify(exactly = 0) { oppgaveService.opprettOppgave(any(), any(), any(), any()) }
    }
}
