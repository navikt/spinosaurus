package no.nav.hag.spinosaurus.exception

open class BehandlingException(
    val feiltype: Feiltype,
    message: String,
    cause: Exception?,
) : RuntimeException(message, cause)

// AktorClient
open class AktoerException(
    feiltype: Feiltype,
    message: String,
    causedBy: Exception?,
) : BehandlingException(feiltype, message, causedBy)

class FantIkkeAktoerException(
    causedBy: java.lang.Exception?,
) : AktoerException(
        Feiltype.AKTØR_IKKE_FUNNET,
        "Fant ikke aktørId",
        causedBy,
    )

// OppgaveClient
open class OppgaveException(
    feiltype: Feiltype,
    message: String,
    causedBy: Exception?,
) : BehandlingException(feiltype, message, causedBy)

class HentOppgaveException(
    journalpostId: String,
    oppgaveType: String,
    cause: Exception?,
) : OppgaveException(
        Feiltype.OPPGAVE_HENT,
        "Feil ved oppslag til oppgave for journalpostId $journalpostId med oppgavetype $oppgaveType!",
        cause,
    )

class OpprettOppgaveException(
    journalpostId: String,
    cause: Exception?,
) : OppgaveException(Feiltype.OPPGAVE_OPPRETT_VANLIG, "Klarte ikke opprette oppgave for journalpostId $journalpostId!", cause)
