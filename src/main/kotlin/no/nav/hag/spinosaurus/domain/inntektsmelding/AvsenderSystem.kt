package no.nav.hag.spinosaurus.domain.inntektsmelding

import kotlinx.serialization.Serializable

@Serializable
data class AvsenderSystem(
    val navn: String,
    val versjon: String,
)
