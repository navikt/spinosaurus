package no.nav.syfo.service

import io.kotest.matchers.shouldBe
import no.nav.helsearbeidsgiver.utils.json.toJson
import no.nav.helsearbeidsgiver.utils.test.json.removeJsonWhitespace
import no.nav.syfo.domain.inntektsmelding.Inntektsmelding
import no.nav.syfo.mockInntektsmeldingSpino
import org.junit.jupiter.api.Test

class InntektsmeldingSerializationTest {
    @Test
    fun `Skal gi forventet JSON`() {
        val im = mockInntektsmeldingSpino()
        val json = im.toJson(Inntektsmelding.serializer()).toString()

        json shouldBe im.hardcodedJson()
    }
}

private fun Inntektsmelding.hardcodedJson(): String =
    """
    {
        "fnr": "$fnr",
        "aktorId": "$aktorId",
        "arkivRefereranse": "$arkivRefereranse",
        "vedtaksperiodeId": "$vedtaksperiodeId",
        "mottattDato": "$mottattDato",
        "arsakTilInnsending": "$arsakTilInnsending",
        "arbeidsgiverOrgnummer": "$arbeidsgiverOrgnummer",
        "kontaktinformasjon": {
            "navn": "${kontaktinformasjon.navn}",
            "telefon": "${kontaktinformasjon.telefon}"
        },
        "arbeidsgiverperioder": [
            {
                "fom": "${arbeidsgiverperioder[0].fom}",
                "tom": "${arbeidsgiverperioder[0].tom}"
            },
            {
                "fom": "${arbeidsgiverperioder[1].fom}",
                "tom": "${arbeidsgiverperioder[1].tom}"
            }
        ],
        "bruttoUtbetalt": $bruttoUtbetalt,
        "begrunnelseRedusert": "$begrunnelseRedusert",
        "beregnetInntekt": $beregnetInntekt,
        "inntektsdato": "$inntektsdato",
        "rapportertInntekt": {
            "endringAarsakerData": [
                {
                    "aarsak": "${rapportertInntekt!!.endringAarsakerData[0].aarsak}",
                    "gjelderFra": ${rapportertInntekt.endringAarsakerData[0].gjelderFra},
                    "bleKjent": ${rapportertInntekt.endringAarsakerData[0].bleKjent},
                    "perioder": []
                },
                {
                    "aarsak": "${rapportertInntekt.endringAarsakerData[1].aarsak}",
                    "gjelderFra": "${rapportertInntekt.endringAarsakerData[1].gjelderFra}",
                    "bleKjent": ${rapportertInntekt.endringAarsakerData[1].bleKjent},
                    "perioder": []
                }
            ]
        },
        "opphørAvNaturalYtelse": [
            {
                "naturalytelse": "${opphørAvNaturalYtelse[0].naturalytelse}",
                "fom": "${opphørAvNaturalYtelse[0].fom}",
                "beloepPrMnd": ${opphørAvNaturalYtelse[0].beloepPrMnd}
            },
            {
                "naturalytelse": "${opphørAvNaturalYtelse[1].naturalytelse}",
                "fom": "${opphørAvNaturalYtelse[1].fom}",
                "beloepPrMnd": ${opphørAvNaturalYtelse[1].beloepPrMnd}
            }
        ],
        "refusjon": {
            "beloepPrMnd": ${refusjon.beloepPrMnd},
            "opphoersdato": null
        },
        "endringerIRefusjon": [
            {
                "beloep": ${endringerIRefusjon[0].beloep},
                "endringsdato": "${endringerIRefusjon[0].endringsdato}"
            },
            {
                "beloep": ${endringerIRefusjon[1].beloep},
                "endringsdato": "${endringerIRefusjon[1].endringsdato}"
            },
            {
                "beloep": ${endringerIRefusjon[2].beloep},
                "endringsdato": "${endringerIRefusjon[2].endringsdato}"
            }
        ],
        "mottaksKanal": "$mottaksKanal",
        "avsenderSystem": {
            "navn": "${avsenderSystem.navn}",
            "versjon": "${avsenderSystem.versjon}"
        },
        "forespurt": $forespurt,
        "harFlereArbeidsforhold": $harFlereArbeidsforhold,
        "arbeidsgiverPrivatFnr": "",
        "arbeidsgiverPrivatAktørId": "",
        "førsteFraværsdag": null,
        "feriePerioder": [],
        "gjenopptakelserNaturalYtelse": [],
        "nærRelasjon": false
    }
    """.removeJsonWhitespace()
