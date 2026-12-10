@file:UseSerializers(UuidSerializer::class)

package no.nav.hag.spinosaurus.api

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Refusjon
import no.nav.helsearbeidsgiver.utils.json.serializer.UuidSerializer
import java.util.UUID

@Serializable
data class RefusjonskravRequest(
    val inntektsmeldingIder: Set<UUID>,
)

@Serializable
data class InntektsmeldingRefusjonskrav(
    val inntektsmeldingId: UUID,
    val refusjonskrav: Refusjon?,
)
