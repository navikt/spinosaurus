@file:UseSerializers(LocalDateSerializer::class)

package no.nav.syfo.domain.inntektsmelding

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import no.nav.helsearbeidsgiver.utils.json.serializer.LocalDateSerializer
import java.time.LocalDate

@Serializable
data class OpphoerAvNaturalytelse(
    val naturalytelse: Naturalytelse,
    val fom: LocalDate,
    val beloepPrMnd: Double,
)
