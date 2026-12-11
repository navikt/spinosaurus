@file:UseSerializers(LocalDateSerializer::class)

package no.nav.hag.spinosaurus.domain.inntektsmelding

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Periode
import no.nav.helsearbeidsgiver.utils.json.serializer.LocalDateSerializer
import java.time.LocalDate

@Serializable
data class RapportertInntekt(
    @Deprecated("Bruk 'endringAarsakerData'. Beholdes for å støtte gamle databaserader.")
    private val endringAarsakData: SpinnInntektEndringAarsak? = null,
    @EncodeDefault
    val endringAarsakerData: List<SpinnInntektEndringAarsak> = listOfNotNull(endringAarsakData),
)

@Serializable
data class SpinnInntektEndringAarsak(
    val aarsak: String,
    @EncodeDefault
    val gjelderFra: LocalDate? = null,
    @EncodeDefault
    val bleKjent: LocalDate? = null,
    @EncodeDefault
    val perioder: List<Periode>? = emptyList(),
)
