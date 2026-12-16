package no.nav.hag.spinosaurus.repository

import java.util.UUID

data class UtsattOppgaveEntitet(
    val inntektsmeldingId: UUID,
    val journalpostId: String,
    val tilstand: Tilstand,
)

enum class Tilstand {
    Utsatt,
    Forkastet,
    Opprettet,
    OpprettetTimeout,
}
