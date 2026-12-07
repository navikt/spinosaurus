package no.nav.syfo.dto

import no.nav.helsearbeidsgiver.utils.wrapper.Fnr
import java.util.UUID

data class InntektsmeldingEntitet(
    val inntektsmeldingId: UUID,
    val fnr: Fnr,
    var aktoerId: String,
    var data: String,
)
