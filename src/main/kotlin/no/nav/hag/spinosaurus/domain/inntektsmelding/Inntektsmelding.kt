@file:UseSerializers(UuidSerializer::class, LocalDateSerializer::class, LocalDateTimeSerializer::class)

package no.nav.hag.spinosaurus.domain.inntektsmelding

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Periode
import no.nav.helsearbeidsgiver.utils.json.serializer.LocalDateSerializer
import no.nav.helsearbeidsgiver.utils.json.serializer.LocalDateTimeSerializer
import no.nav.helsearbeidsgiver.utils.json.serializer.UuidSerializer
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

@Serializable
data class Inntektsmelding(
    val fnr: String,
    // kan være null i databasen, men egen kolonne har alltid aktør-ID
    var aktorId: String,
    val arkivRefereranse: String,
    @EncodeDefault
    val vedtaksperiodeId: UUID? = null,
    val mottattDato: LocalDateTime,
    val arsakTilInnsending: String,
    // Avsender
    val arbeidsgiverOrgnummer: String?,
    val kontaktinformasjon: Kontaktinformasjon,
    // Arbeidsgiverperiode
    val arbeidsgiverperioder: List<Periode>,
    val bruttoUtbetalt: Double?,
    val begrunnelseRedusert: String,
    // Inntekt
    val beregnetInntekt: Double?,
    val inntektsdato: LocalDate? = null,
    @EncodeDefault
    val rapportertInntekt: RapportertInntekt? = null,
    // Naturalytelse
    val opphørAvNaturalYtelse: List<OpphoerAvNaturalytelse>,
    // Refusjon
    @EncodeDefault
    val refusjon: Refusjon,
    val endringerIRefusjon: List<EndringIRefusjon>,
    // Inntektsmeldingstype
    @EncodeDefault
    val mottaksKanal: MottaksKanal = utledMottakskanal(avsenderSystem.navn),
    val avsenderSystem: AvsenderSystem,
    @EncodeDefault
    val forespurt: Boolean = false,
    @EncodeDefault
    val harFlereArbeidsforhold: Boolean = false,
    // Resterende felter brukes ikke lenger, men finnes i gamle databaserader
    @EncodeDefault
    val arbeidsgiverPrivatFnr: String? = null,
    @EncodeDefault
    val arbeidsgiverPrivatAktørId: String? = null,
    val førsteFraværsdag: LocalDate?,
    val feriePerioder: List<Periode>,
    val gjenopptakelserNaturalYtelse: List<GjenopptakelseNaturalytelse>,
    val nærRelasjon: Boolean?,
)

// For å støtte gamle verdier som mangler mottakskanal
private fun utledMottakskanal(avsenderSystemNavn: String?): MottaksKanal =
    when (avsenderSystemNavn) {
        "NAV_NO",
        "NAV_NO_SELVBESTEMT",
        -> MottaksKanal.NAV_NO

        else -> MottaksKanal.ALTINN
    }
