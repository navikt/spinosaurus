package no.nav.syfo.domain.inntektsmelding

import kotlinx.serialization.Serializable

@Serializable
data class AvsenderSystem(
    val navn: String,
    val versjon: String,
)
