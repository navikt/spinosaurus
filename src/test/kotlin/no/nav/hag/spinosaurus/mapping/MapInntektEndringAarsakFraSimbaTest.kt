package no.nav.hag.spinosaurus.mapping

import no.nav.hag.spinosaurus.domain.inntektsmelding.SpinnInntektEndringAarsak
import no.nav.hag.spinosaurus.mockInntektsmelding
import no.nav.hag.spinosaurus.mockTilSpinoInntektsmelding
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Bonus
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Feilregistrert
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Ferie
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Ferietrekk
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.InntektEndringAarsak
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.NyStilling
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.NyStillingsprosent
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Nyansatt
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Permisjon
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Permittering
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Sykefravaer
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Tariffendring
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.VarigLoennsendring
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.til
import no.nav.helsearbeidsgiver.utils.test.date.januar
import no.nav.helsearbeidsgiver.utils.test.date.mai
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource

class MapInntektEndringAarsakFraSimbaTest {
    companion object {
        // SpinnInntektEndringAarsak som tilsvarer InntektEndringAarsak
        @JvmStatic
        fun inntektEndringerProvider(): List<Pair<SpinnInntektEndringAarsak, InntektEndringAarsak>> {
            val perioder = listOf(1.januar til 31.januar)
            return listOf(
                SpinnInntektEndringAarsak("Bonus") to Bonus,
                SpinnInntektEndringAarsak("Feilregistrert") to Feilregistrert,
                SpinnInntektEndringAarsak("Ferie", perioder = perioder) to Ferie(perioder),
                SpinnInntektEndringAarsak("Ferietrekk") to Ferietrekk,
                SpinnInntektEndringAarsak("Nyansatt") to Nyansatt,
                SpinnInntektEndringAarsak("NyStilling", gjelderFra = 1.januar) to NyStilling(gjelderFra = 1.januar),
                SpinnInntektEndringAarsak("NyStillingsprosent", gjelderFra = 1.januar) to NyStillingsprosent(gjelderFra = 1.januar),
                SpinnInntektEndringAarsak("Permisjon", perioder = perioder) to Permisjon(perioder),
                SpinnInntektEndringAarsak("Permittering", perioder = perioder) to Permittering(perioder),
                SpinnInntektEndringAarsak("Sykefravaer", perioder = perioder) to Sykefravaer(perioder),
                SpinnInntektEndringAarsak(
                    "Tariffendring",
                    gjelderFra = 1.januar,
                    bleKjent = 1.mai,
                ) to Tariffendring(gjelderFra = 1.januar, bleKjent = 1.mai),
                SpinnInntektEndringAarsak("VarigLonnsendring", gjelderFra = 1.januar) to VarigLoennsendring(gjelderFra = 1.januar),
            )
        }
    }

    @ParameterizedTest
    @MethodSource("inntektEndringerProvider")
    fun `InntektEndringAarsak mappes til riktig SpinnInntektEndringAarsak`(pair: Pair<SpinnInntektEndringAarsak, InntektEndringAarsak>) {
        val (spinnInntektEndringAarsak, inntektEndringAarsak) = pair
        val im =
            mockInntektsmelding().let {
                it.copy(
                    inntekt =
                        it.inntekt?.copy(
                            endringAarsaker = listOf(inntektEndringAarsak),
                        ),
                )
            }

        val mapped = mockTilSpinoInntektsmelding(im = im)

        assertEquals(spinnInntektEndringAarsak, mapped.rapportertInntekt?.endringAarsakerData?.get(0))
    }
}
