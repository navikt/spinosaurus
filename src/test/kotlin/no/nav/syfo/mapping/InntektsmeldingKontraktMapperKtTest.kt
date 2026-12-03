package no.nav.syfo.mapping

import no.nav.helsearbeidsgiver.utils.json.fromJson
import no.nav.helsearbeidsgiver.utils.test.date.april
import no.nav.helsearbeidsgiver.utils.test.date.mars
import no.nav.helsearbeidsgiver.utils.test.json.removeJsonWhitespace
import no.nav.inntektsmeldingkontrakt.Arbeidsgivertype
import no.nav.syfo.domain.inntektsmelding.RapportertInntekt
import no.nav.syfo.mockInntektsmeldingSpino
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class InntektsmeldingKontraktMapperKtTest {
    @Test
    fun skal_mappe_perioder() {
        val agp = mapArbeidsgiverperioder(mockInntektsmeldingSpino())
        assertThat(agp.size).isEqualTo(2)

        assertThat(agp[0].fom).isEqualTo(29.mars)
        assertThat(agp[0].tom).isEqualTo(2.april)
        assertThat(agp[1].fom).isEqualTo(6.april)
        assertThat(agp[1].tom).isEqualTo(16.april)
    }

    @Test
    fun skal_finne_arbeidsgivertype_virksomhet() {
        assertThat(mapArbeidsgivertype(mockInntektsmeldingSpino())).isEqualTo(Arbeidsgivertype.VIRKSOMHET)
    }

    @Test
    fun skal_finne_arbeidsgivertype_privat() {
        assertThat(
            mapArbeidsgivertype(
                mockInntektsmeldingSpino().copy(arbeidsgiverOrgnummer = null, arbeidsgiverPrivatFnr = "00"),
            ),
        ).isEqualTo(Arbeidsgivertype.PRIVAT)
    }

    @Test
    fun `RapportertInntekt med endringAarsakerData blir deserialisert riktig `() {
        val rapportertInntekt =
            """
            {
                "endringAarsakData": null,
                "endringAarsakerData": [
                    {
                        "aarsak": "NyStillingsprosent",
                        "bleKjent": null,
                        "perioder": null,
                        "gjelderFra": "2024-11-01"
                    }
                ]
            }
            """.removeJsonWhitespace()
                .fromJson(RapportertInntekt.serializer())

        assertThat(rapportertInntekt.endringAarsakerData).isNotEmpty()
        assertThat(rapportertInntekt.endringAarsakerData.first().aarsak).isEqualTo("NyStillingsprosent")
        assertThat(rapportertInntekt.endringAarsakerData.first().gjelderFra).isEqualTo("2024-11-01")
        assertThat(rapportertInntekt.endringAarsakerData.first().bleKjent).isNull()
        assertThat(rapportertInntekt.endringAarsakerData.first().perioder).isNull()
    }
}
