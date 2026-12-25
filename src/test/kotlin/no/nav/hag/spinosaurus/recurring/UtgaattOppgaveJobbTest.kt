package no.nav.hag.spinosaurus.recurring

import io.mockk.Runs
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.verifySequence
import no.nav.hag.spinosaurus.mockUtsattOppgave
import no.nav.hag.spinosaurus.service.Handling
import no.nav.hag.spinosaurus.service.UtsattOppgaveService
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class UtgaattOppgaveJobbTest {
    private val utsattOppgaveService = mockk<UtsattOppgaveService>()
    private val utgaattOppgaveJobb =
        UtgaattOppgaveJobb(
            utsattOppgaveService = utsattOppgaveService,
            isPodLeader = { true },
        )

    @BeforeEach
    fun setup() {
        clearAllMocks()
    }

    @Test
    fun `Oppretter oppgave ved timout og lagrer tilstand OpprettetTimeout`() {
        val oppgave = mockUtsattOppgave()

        every { utsattOppgaveService.hentUtgaatteOppgaver() } returns listOf(oppgave)
        every { utsattOppgaveService.behandle(any(), any()) } just Runs

        utgaattOppgaveJobb.doJob()

        verifySequence {
            utsattOppgaveService.hentUtgaatteOppgaver()
            utsattOppgaveService.behandle(oppgave, Handling.OpprettGosysTimeout)
        }
    }
}
