package no.nav.hag.spinosaurus.exception

enum class Feiltype(
    val navn: String,
) {
    AKTOER_IKKE_FUNNET("aktoer_ikke_funnet"),
    OPPGAVE_HENT("oppgave_hent"),
}
