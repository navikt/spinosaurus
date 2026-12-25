package no.nav.hag.spinosaurus.exception

sealed class BehandlingException(
    val feiltype: Feiltype,
    message: String,
    cause: Exception?,
) : RuntimeException(message, cause)

// AktorClient
class FantIkkeAktoerException :
    BehandlingException(
        Feiltype.AKTOER_IKKE_FUNNET,
        "Fant ikke aktørId",
        null,
    )

// OppgaveClient
class HentOppgaveException(
    journalpostId: String,
    oppgaveType: String,
    cause: Exception,
) : BehandlingException(
        Feiltype.OPPGAVE_HENT,
        "Feil ved oppslag til oppgave for journalpostId $journalpostId med oppgavetype $oppgaveType!",
        cause,
    )
