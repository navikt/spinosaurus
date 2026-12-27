package no.nav.hag.spinosaurus.mapping

import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import no.nav.hag.kontrakt.inntektsmelding.Arbeidsgivertype
import no.nav.hag.spinosaurus.domain.inntektsmelding.RapportertInntekt
import no.nav.hag.spinosaurus.mockInntektsmeldingSpino
import no.nav.helsearbeidsgiver.utils.json.fromJson
import no.nav.helsearbeidsgiver.utils.test.date.april
import no.nav.helsearbeidsgiver.utils.test.date.mars
import no.nav.helsearbeidsgiver.utils.test.date.november
import no.nav.helsearbeidsgiver.utils.test.json.removeJsonWhitespace
import org.junit.jupiter.api.Test

class MapInntektsmeldingKontraktKtTest {
    @Test
    fun skal_mappe_perioder() {
        val agp = mapArbeidsgiverperioder(mockInntektsmeldingSpino())

        agp shouldHaveSize 2

        agp[0].fom shouldBe 29.mars
        agp[0].tom shouldBe 2.april

        agp[1].fom shouldBe 6.april
        agp[1].tom shouldBe 16.april
    }

    @Test
    fun skal_finne_arbeidsgivertype_virksomhet() {
        mapArbeidsgivertype(mockInntektsmeldingSpino()) shouldBe Arbeidsgivertype.VIRKSOMHET
    }

    @Test
    fun skal_finne_arbeidsgivertype_privat() {
        mapArbeidsgivertype(
            mockInntektsmeldingSpino().copy(arbeidsgiverOrgnummer = null, arbeidsgiverPrivatFnr = "00"),
        ) shouldBe Arbeidsgivertype.PRIVAT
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

        rapportertInntekt.endringAarsakerData.firstOrNull().shouldNotBeNull().also { endringAarsak ->
            endringAarsak.aarsak shouldBe "NyStillingsprosent"
            endringAarsak.gjelderFra shouldBe 1.november(2024)
            endringAarsak.bleKjent.shouldBeNull()
            endringAarsak.perioder.shouldBeNull()
        }
    }
}
