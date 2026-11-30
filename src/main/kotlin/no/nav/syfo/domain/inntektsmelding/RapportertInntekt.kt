package no.nav.syfo.domain.inntektsmelding

import no.nav.syfo.domain.Periode
import java.time.LocalDate

/**
 * Basert på Inntekt fra Simba
 * @see no.nav.helsearbeidsgiver.domene.inntektsmelding.deprecated.Inntekt
 **/

data class RapportertInntekt(
    @Deprecated("Bruk 'endringAarsakerData'. Beholdes for å støtte gamle databaserader.")
    private val endringAarsakData: SpinnInntektEndringAarsak? = null,
    val endringAarsakerData: List<SpinnInntektEndringAarsak> = listOfNotNull(endringAarsakData),
)

data class SpinnInntektEndringAarsak(
    val aarsak: String,
    val perioder: List<Periode>? = null,
    val gjelderFra: LocalDate? = null,
    val bleKjent: LocalDate? = null,
)
