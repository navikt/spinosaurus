@file:UseSerializers(LocalDateSerializer::class)

package no.nav.hag.spinosaurus.domain.inntektsmelding

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import no.nav.helsearbeidsgiver.utils.json.serializer.LocalDateSerializer
import java.time.LocalDate

@Serializable
data class GjenopptakelseNaturalytelse(
    val naturalytelse: Naturalytelse,
    val fom: LocalDate,
    val beloepPrMnd: Double,
)
