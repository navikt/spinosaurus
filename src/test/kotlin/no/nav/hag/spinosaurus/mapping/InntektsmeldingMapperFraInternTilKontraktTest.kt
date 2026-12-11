package no.nav.hag.spinosaurus.mapping

import no.nav.hag.spinosaurus.domain.inntektsmelding.AvsenderSystem
import no.nav.hag.spinosaurus.domain.inntektsmelding.Inntektsmelding
import no.nav.hag.spinosaurus.domain.inntektsmelding.Kontaktinformasjon
import no.nav.hag.spinosaurus.domain.inntektsmelding.MottaksKanal
import no.nav.hag.spinosaurus.domain.inntektsmelding.RapportertInntekt
import no.nav.hag.spinosaurus.domain.inntektsmelding.SpinnInntektEndringAarsak
import no.nav.hag.spinosaurus.mockInntektsmeldingSpino
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.RedusertLoennIAgp
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.til
import no.nav.helsearbeidsgiver.utils.test.date.januar
import no.nav.inntektsmeldingkontrakt.ArsakTilInnsending
import no.nav.inntektsmeldingkontrakt.Format
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.util.UUID
import no.nav.inntektsmeldingkontrakt.Inntektsmelding as InntektsmeldingKontrakt
import no.nav.inntektsmeldingkontrakt.MottaksKanal as MottaksKanalKontrakt

class InntektsmeldingMapperFraInternTilKontraktTest {
    @Test
    fun mapInntektsmeldingKontraktUtenBegrunnelseOgBeloep() {
        val internInntektsmelding =
            mockInntektsmeldingSpino().copy(
                bruttoUtbetalt = null,
                begrunnelseRedusert = "",
            )
        val inntektsmelding = mapImKontrakt(internInntektsmelding)
        assertNull(inntektsmelding.bruttoUtbetalt)
        assertEquals("", inntektsmelding.begrunnelseForReduksjonEllerIkkeUtbetalt)
    }

    @Test
    fun mapInntektsmeldingKontrakt() {
        val bruttoUtbetalt = 39013.0
        val begrunnelse = RedusertLoennIAgp.Begrunnelse.FerieEllerAvspasering.name
        val innsenderNavn = "André Bjørke"
        val innsenderTelefon = "22555555"
        val inntektEndringAarsak =
            SpinnInntektEndringAarsak(
                aarsak = "Ferie",
                perioder = listOf(1.januar(2021) til 31.januar(2021)),
            )
        val internInntektsmelding =
            mockInntektsmeldingSpino().copy(
                bruttoUtbetalt = bruttoUtbetalt,
                begrunnelseRedusert = begrunnelse,
                kontaktinformasjon = Kontaktinformasjon(navn = innsenderNavn, telefon = innsenderTelefon),
                avsenderSystem = AvsenderSystem("NAV_NO", "1.0"),
                rapportertInntekt =
                    RapportertInntekt(
                        endringAarsakerData = listOf(inntektEndringAarsak),
                    ),
            )
        val inntektsmelding = mapImKontrakt(internInntektsmelding)
        assertEquals(bruttoUtbetalt, inntektsmelding.bruttoUtbetalt?.toDouble())
        assertEquals(begrunnelse, inntektsmelding.begrunnelseForReduksjonEllerIkkeUtbetalt)
        assertEquals(innsenderNavn, inntektsmelding.innsenderFulltNavn)
        assertEquals(innsenderTelefon, inntektsmelding.innsenderTelefon)
        assertEquals(1, inntektsmelding.inntektEndringAarsaker?.size)
        assertEquals(
            inntektEndringAarsak.perioder?.toString(),
            inntektsmelding.inntektEndringAarsaker
                ?.firstOrNull()
                ?.perioder
                .toString(),
        )
        assertEquals(inntektEndringAarsak.aarsak, inntektsmelding.inntektEndringAarsaker?.firstOrNull()?.aarsak)
        assertEquals(inntektEndringAarsak.gjelderFra, inntektsmelding.inntektEndringAarsaker?.firstOrNull()?.gjelderFra)
        assertEquals(inntektEndringAarsak.bleKjent, inntektsmelding.inntektEndringAarsaker?.firstOrNull()?.bleKjent)
        assertEquals(internInntektsmelding.mottaksKanal.name, inntektsmelding.mottaksKanal?.name)
    }

    @Test
    fun mapInntektsmeldingKontraktMedOgUtenVedtaksperiodeId() {
        val inntektsmelding = mockInntektsmeldingSpino().copy(vedtaksperiodeId = null)
        val kontraktIM = mapImKontrakt(inntektsmelding)

        assertNull(kontraktIM.vedtaksperiodeId)
        assertEquals(inntektsmelding.mottaksKanal.name, kontraktIM.mottaksKanal?.name)

        val vedtaksperiodeId = UUID.randomUUID()
        val inntektsmeldingMedVedtaksperiodeID = inntektsmelding.copy(vedtaksperiodeId = vedtaksperiodeId)
        val kontraktIMMedVedtaksperiodeId = mapImKontrakt(inntektsmeldingMedVedtaksperiodeID)

        assertEquals(vedtaksperiodeId, kontraktIMMedVedtaksperiodeId.vedtaksperiodeId)
    }

    @ParameterizedTest
    @ValueSource(strings = arrayOf("Ny", "ny", "TEST", "ugyldig", "", "ENDRING", "Endret"))
    fun `mapInntektsmeldingKontrakt felt arsakTilInnsending settes til defaultverdi Ny ved ugyldige verdier`(aarsak: String) {
        val inntektsmelding = mockInntektsmeldingSpino().copy(arsakTilInnsending = aarsak)
        val kontraktIM = mapImKontrakt(inntektsmelding)
        assertEquals(ArsakTilInnsending.Ny, kontraktIM.arsakTilInnsending)
    }

    @Test
    fun `mapInntektsmeldingKontrakt felt arsakTilInnsending settes til Endring`() {
        val inntektsmelding = mockInntektsmeldingSpino().copy(arsakTilInnsending = "Endring")
        val kontraktIM = mapImKontrakt(inntektsmelding)
        assertEquals(ArsakTilInnsending.Endring, kontraktIM.arsakTilInnsending)
    }

    @Test
    fun `mapInntektsmeldingKontrakt felt mottakskanal settes riktig`() {
        val altinnPortalInntektsmelding =
            mockInntektsmeldingSpino().copy(
                avsenderSystem = MockData.avsenderAltinn,
                mottaksKanal = MottaksKanal.ALTINN,
            )
        val kontraktIM = mapImKontrakt(altinnPortalInntektsmelding)
        assertEquals(MottaksKanalKontrakt.ALTINN, kontraktIM.mottaksKanal)
        assertEquals(Format.Inntektsmelding, kontraktIM.format)
        assertFalse(kontraktIM.forespurt)
    }

    @Test
    fun `mapInntektsmeldingKontrakt felt mottakskanal settes til nav_no`() {
        val altinnPortalInntektsmelding =
            mockInntektsmeldingSpino().copy(
                avsenderSystem = MockData.avsenderNavPortal,
                mottaksKanal = MottaksKanal.NAV_NO,
                forespurt = true,
            )
        val kontraktIM = mapImKontrakt(altinnPortalInntektsmelding)
        assertEquals(MottaksKanalKontrakt.NAV_NO, kontraktIM.mottaksKanal)
        assertEquals(Format.Arbeidsgiveropplysninger, kontraktIM.format)
        assertTrue(kontraktIM.forespurt)
    }

    @Test
    fun `mapInntektsmeldingKontrakt felt mottakskanal settes til hr_system_api`() {
        val altinnPortalInntektsmelding =
            mockInntektsmeldingSpino().copy(
                avsenderSystem = MockData.avsenderTigerSys,
                mottaksKanal = MottaksKanal.HR_SYSTEM_API,
                forespurt = true,
            )
        val kontraktIM = mapImKontrakt(altinnPortalInntektsmelding)
        assertEquals(MottaksKanalKontrakt.HR_SYSTEM_API, kontraktIM.mottaksKanal)
        assertEquals(Format.Arbeidsgiveropplysninger, kontraktIM.format)
        assertTrue(kontraktIM.forespurt)
    }
}

private fun mapImKontrakt(inntektsmelding: Inntektsmelding): InntektsmeldingKontrakt =
    mapInntektsmeldingKontrakt(
        arbeidstakerAktoerId = "123",
        arkivreferanse = "arkivref123",
        inntektsmeldingId = UUID.randomUUID(),
        inntektsmelding = inntektsmelding,
    )

private object MockData {
    val avsenderAltinn = AvsenderSystem("AltinnPortal", "1.0")
    val avsenderNavPortal = AvsenderSystem("NAV_PORTAL", "1.0")
    val avsenderTigerSys = AvsenderSystem("Tigersys", "3.0")
}
