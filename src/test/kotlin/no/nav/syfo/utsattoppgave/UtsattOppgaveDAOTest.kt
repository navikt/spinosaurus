package no.nav.syfo.utsattoppgave

import no.nav.syfo.dto.Tilstand
import no.nav.syfo.dto.UtsattOppgaveEntitet
import no.nav.syfo.repository.UtsattOppgaveRepository
import no.nav.syfo.repository.UtsattOppgaveRepositoryMockk
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.LocalDateTime.now
import java.util.UUID

class UtsattOppgaveDAOTest {
    val repository: UtsattOppgaveRepository = UtsattOppgaveRepositoryMockk()
    val utsattOppgaveDAO = UtsattOppgaveDAO(repository)

    @BeforeEach
    fun setup() {
        repository.deleteAll()
    }

    @Test
    fun `kan opprette oppgave`() {
        val oppgave1 = oppgave()
        utsattOppgaveDAO.opprett(oppgave1)
        val oppgave = utsattOppgaveDAO.finn(oppgave1.inntektsmeldingId.toString())
        assertNotNull(oppgave)
        assertEquals(oppgave1.arkivreferanse, oppgave!!.arkivreferanse)
    }

    @Test
    fun `to fremtidige oppgaver har forskjellig id`() {
        val oppgave1 = oppgave()
        val oppgave2 = oppgave()
        val id1 = utsattOppgaveDAO.opprett(oppgave1)
        val id2 = utsattOppgaveDAO.opprett(oppgave2)

        val funnetOppgave1 = utsattOppgaveDAO.finn(oppgave1.inntektsmeldingId.toString())!!
        assertEquals(id1, funnetOppgave1.id)
        val funnetOppgave2 = utsattOppgaveDAO.finn(oppgave2.inntektsmeldingId.toString())!!
        assertEquals(id2, funnetOppgave2.id)
    }

    @Test
    fun `kan oppdatere tilstand til en oppgave`() {
        val oppgave1 = oppgave()
        val oppgave2 = oppgave()
        utsattOppgaveDAO.opprett(oppgave1)
        utsattOppgaveDAO.opprett(oppgave2)

        utsattOppgaveDAO.oppdater(
            oppgave1.copy(
                tilstand = Tilstand.Forkastet,
            ),
        )

        val funnetOppgave1 = utsattOppgaveDAO.finn(oppgave1.inntektsmeldingId.toString())!!
        assertEquals(Tilstand.Forkastet, funnetOppgave1.tilstand)
        val funnetOppgave2 = utsattOppgaveDAO.finn(oppgave2.inntektsmeldingId.toString())!!
        assertEquals(Tilstand.Utsatt, funnetOppgave2.tilstand)
    }

    @Test
    fun `finner ikke oppgave på manglende inntektsmelding`() {
        val maybeOppgave = utsattOppgaveDAO.finn(UUID.randomUUID().toString())
        Assertions.assertNull(maybeOppgave)
    }

    private fun oppgave() =
        UtsattOppgaveEntitet(
            fnr = "fnr",
            aktørId = "aktørId",
            journalpostId = "journalpostId",
            arkivreferanse = "arkivreferanse",
            timeout = now(),
            inntektsmeldingId = UUID.randomUUID(),
            tilstand = Tilstand.Utsatt,
            gosysOppgaveId = null,
            oppdatert = null,
            speil = false,
            utbetalingBruker = false,
        )
}
