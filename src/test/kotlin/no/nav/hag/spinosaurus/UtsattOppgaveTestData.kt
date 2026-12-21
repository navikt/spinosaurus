package no.nav.hag.spinosaurus

import no.nav.hag.spinosaurus.repository.Tilstand
import no.nav.hag.spinosaurus.repository.UtsattOppgaveEntitet
import java.util.UUID

object UtsattOppgaveTestData {
    val oppgave =
        UtsattOppgaveEntitet(
            inntektsmeldingId = UUID.randomUUID(),
            journalpostId = "journalpostId",
            tilstand = Tilstand.Utsatt,
        )

    val inntektsmeldingIkkeFravaer =
        mockInntektsmeldingSpino().copy(begrunnelseRedusert = "IkkeFravaer")
}
