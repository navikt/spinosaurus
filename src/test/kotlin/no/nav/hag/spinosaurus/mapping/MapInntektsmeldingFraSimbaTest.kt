package no.nav.hag.spinosaurus.mapping

import io.kotest.matchers.collections.shouldBeEmpty
import no.nav.hag.spinosaurus.domain.inntektsmelding.Naturalytelse
import no.nav.hag.spinosaurus.mockInntektsmelding
import no.nav.hag.spinosaurus.mockTilSpinoInntektsmelding
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Arbeidsforhold
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Bonus
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.FlereArbeidsforhold
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Inntekt
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Inntektsmelding
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.RedusertLoennIAgp
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Refusjon
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.RefusjonEndring
import no.nav.helsearbeidsgiver.utils.test.date.desember
import no.nav.helsearbeidsgiver.utils.test.date.mai
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.util.UUID
import no.nav.hag.spinosaurus.mapping.Avsender as MuligAvsender
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Naturalytelse as NaturalytelseSimba

class MapInntektsmeldingFraSimbaTest {
    @Test
    fun mapInntektsmeldingMedNaturalytelser() {
        val naturalytelser = NaturalytelseSimba.Kode.entries.map { NaturalytelseSimba(it, 1.0, LocalDate.now()) }
        val antallNaturalytelser = naturalytelser.count()
        val imd =
            mockInntektsmelding().copy(
                naturalytelser = naturalytelser,
            )
        val mapped = mockTilSpinoInntektsmelding(im = imd)
        assertEquals(antallNaturalytelser, mapped.opphørAvNaturalYtelse.size)
        val naturalytelse = mapped.opphørAvNaturalYtelse[0]
        assertEquals(Naturalytelse.AKSJERGRUNNFONDSBEVISTILUNDERKURS, naturalytelse.naturalytelse)
    }

    @Test
    fun mapRefusjon() {
        val refusjonEndringer = listOf(RefusjonEndring(123.0, 1.desember(2025)))
        val refusjon = Refusjon(10.0, refusjonEndringer)
        val mapped = mockTilSpinoInntektsmelding(im = mockInntektsmelding().copy(refusjon = refusjon))
        assertNull(mapped.refusjon.opphoersdato)
        assertEquals(1, mapped.endringerIRefusjon.size)
    }

    @Test
    fun mapBegrunnelseRedusert() {
        RedusertLoennIAgp.Begrunnelse.entries.forEach { begrunnelse ->
            val im =
                mockInntektsmelding().let {
                    it.copy(
                        agp =
                            it.agp?.copy(
                                redusertLoennIAgp =
                                    RedusertLoennIAgp(
                                        beloep = 1.0,
                                        begrunnelse = begrunnelse,
                                    ),
                            ),
                    )
                }

            val mapped = mockTilSpinoInntektsmelding(im = im)

            assertEquals(begrunnelse.name, mapped.begrunnelseRedusert, "Feil ved mapping: $begrunnelse")
            assertEquals(1.0, mapped.bruttoUtbetalt, "Feil ved mapping: $begrunnelse")
        }
    }

    @Test
    fun mapIngenBegrunnelseRedusert() {
        val im =
            mockInntektsmelding().let {
                it.copy(
                    agp =
                        it.agp?.copy(
                            redusertLoennIAgp = null,
                        ),
                )
            }
        val mapped = mockTilSpinoInntektsmelding(im = im)
        assertEquals("", mapped.begrunnelseRedusert)
        assertNull(mapped.bruttoUtbetalt)
    }

    @Test
    fun mapInntektEndringAarsak() {
        val im =
            mockInntektsmelding().copy(
                inntekt =
                    Inntekt(
                        beloep = 60_000.0,
                        inntektsdato = 3.mai,
                        endringAarsaker = listOf(Bonus),
                    ),
            )
        val mapped = mockTilSpinoInntektsmelding(im = im)
        val endringAarsak = mapped.rapportertInntekt?.endringAarsakerData?.get(0)!!
        assertEquals("Bonus", endringAarsak.aarsak)
        endringAarsak.perioder.shouldBeEmpty()
        assertNull(endringAarsak.gjelderFra)
        assertNull(endringAarsak.bleKjent)
    }

    @Test
    fun mapVedtaksperiodeID() {
        val im = mockTilSpinoInntektsmelding(im = mockInntektsmelding().copy(vedtaksperiodeId = null))
        assertNull(im.vedtaksperiodeId)
        val vedtaksperiodeId = UUID.randomUUID()
        val im2 = mockTilSpinoInntektsmelding(im = mockInntektsmelding().copy(vedtaksperiodeId = vedtaksperiodeId))
        assertEquals(vedtaksperiodeId, im2.vedtaksperiodeId)
    }

    @Test
    fun mapHarFlereArbeidsforholdDefaultFalse() {
        val mapped = mockTilSpinoInntektsmelding(im = mockInntektsmelding())
        assertFalse(mapped.harFlereArbeidsforhold)
    }

    @Test
    fun mapHarFlereArbeidsforholdTrue() {
        val flereArbeidsforhold =
            FlereArbeidsforhold(
                harLikLoenn = false,
                erSykmeldtFraAlle = false,
                arbeidsforhold =
                    listOf(
                        Arbeidsforhold(
                            inkludertISykefravaer = true,
                            yrkesbeskrivelse = "Snekker",
                            stillingsprosent = 50.0,
                            inntekt = 30000.0,
                        ),
                        Arbeidsforhold(
                            inkludertISykefravaer = false,
                            yrkesbeskrivelse = "Maler",
                            stillingsprosent = 50.0,
                            inntekt = 20000.0,
                        ),
                    ),
            )
        val im =
            mockInntektsmelding().copy(
                type =
                    Inntektsmelding.Type.Forespurt(
                        id = UUID.randomUUID(),
                        flereArbeidsforhold = flereArbeidsforhold,
                    ),
            )
        val mapped = mockTilSpinoInntektsmelding(im = im)
        assertTrue(mapped.harFlereArbeidsforhold)
    }

    @Test
    fun mapAvsenderForSelvbestemtOgVanlig() {
        val selvbestemtIm =
            mockInntektsmelding().copy(
                type = Inntektsmelding.Type.Selvbestemt(UUID.randomUUID()),
            )
        val selvbestemtMapped = mockTilSpinoInntektsmelding(im = selvbestemtIm)
        assertEquals(MuligAvsender.NAV_NO_SELVBESTEMT, selvbestemtMapped.avsenderSystem.navn)
        assertEquals("1.0", selvbestemtMapped.avsenderSystem.versjon)

        val mapped = mockTilSpinoInntektsmelding(im = mockInntektsmelding())
        assertEquals(MuligAvsender.NAV_NO, mapped.avsenderSystem.navn)
        assertEquals("1.0", mapped.avsenderSystem.versjon)
    }
}
