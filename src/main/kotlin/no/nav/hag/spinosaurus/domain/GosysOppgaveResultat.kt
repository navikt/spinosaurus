package no.nav.hag.spinosaurus.domain

data class GosysOppgaveResultat(
    val oppgaveId: Int,
    val duplikat: Boolean,
    val utbetalingBruker: Boolean,
)
