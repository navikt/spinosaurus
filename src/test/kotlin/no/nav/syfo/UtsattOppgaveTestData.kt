package no.nav.syfo

import no.nav.helsearbeidsgiver.utils.test.date.april
import no.nav.helsearbeidsgiver.utils.test.wrapper.genererGyldig
import no.nav.helsearbeidsgiver.utils.wrapper.Fnr
import no.nav.syfo.dto.Tilstand
import no.nav.syfo.dto.UtsattOppgaveEntitet
import java.util.UUID

object UtsattOppgaveTestData {
    val oppgave =
        UtsattOppgaveEntitet(
            fnr = Fnr.genererGyldig().toString(),
            aktørId = "aktoerId",
            journalpostId = "journalpostId",
            arkivreferanse = "123",
            timeout = 6.april(2023).atTime(9, 0),
            inntektsmeldingId = UUID.randomUUID(),
            tilstand = Tilstand.Utsatt,
            gosysOppgaveId = null,
            oppdatert = null,
            speil = false,
            utbetalingBruker = false,
        )

    val inntektsmeldingIkkeFravaer =
        mockInntektsmeldingSpino().copy(begrunnelseRedusert = "IkkeFravaer")
}
