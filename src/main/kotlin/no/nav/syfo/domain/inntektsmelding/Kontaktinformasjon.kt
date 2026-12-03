package no.nav.syfo.domain.inntektsmelding

import kotlinx.serialization.Serializable

@Serializable
data class Kontaktinformasjon(
    val navn: String?,
    val telefon: String?,
)
