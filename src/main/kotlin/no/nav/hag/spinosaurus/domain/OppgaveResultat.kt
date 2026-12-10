package no.nav.hag.spinosaurus.domain

data class OppgaveResultat(
    val oppgaveId: Int,
    val duplikat: Boolean,
    val utbetalingBruker: Boolean,
)
