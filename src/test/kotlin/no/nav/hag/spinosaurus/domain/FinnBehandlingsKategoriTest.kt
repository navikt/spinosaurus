package no.nav.hag.spinosaurus.domain

import no.nav.hag.spinosaurus.domain.inntektsmelding.Refusjon
import no.nav.hag.spinosaurus.mockInntektsmeldingSpino
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate

class FinnBehandlingsKategoriTest {
    @Test
    fun krever_ikke_refusjon_ved_null_beløp() {
        val inntektsmelding =
            mockInntektsmeldingSpino().copy(
                refusjon =
                    Refusjon(
                        beloepPrMnd = null,
                        opphoersdato = LocalDate.now(),
                    ),
                beregnetInntekt = 11000.0,
            )
        assertEquals(
            BehandlingsKategori.IKKE_REFUSJON,
            finnBehandlingsKategori(inntektsmelding = inntektsmelding, speilRelatert = false, gjelderUtland = false),
        )
    }

    @Test
    fun krever_ikke_refusjon_ved_tomt_beløp() {
        val inntektsmelding =
            mockInntektsmeldingSpino().copy(
                refusjon =
                    Refusjon(
                        beloepPrMnd = 0.2,
                        opphoersdato = LocalDate.now(),
                    ),
                beregnetInntekt = 11000.0,
            )
        assertEquals(
            BehandlingsKategori.IKKE_REFUSJON,
            finnBehandlingsKategori(inntektsmelding = inntektsmelding, speilRelatert = false, gjelderUtland = false),
        )
    }

    @Test
    fun krever_refusjon_med_dato() {
        val inntektsmelding =
            mockInntektsmeldingSpino().copy(
                refusjon =
                    Refusjon(
                        beloepPrMnd = 14000.0,
                        opphoersdato = LocalDate.now(),
                    ),
                beregnetInntekt = 11000.0,
            )
        assertEquals(
            BehandlingsKategori.REFUSJON_MED_DATO,
            finnBehandlingsKategori(inntektsmelding = inntektsmelding, speilRelatert = false, gjelderUtland = false),
        )
    }

    @Test
    fun krever_refusjon_mindre_månedslønn() {
        val inntektsmelding =
            mockInntektsmeldingSpino().copy(
                refusjon =
                    Refusjon(
                        beloepPrMnd = 10000.0,
                        opphoersdato = null,
                    ),
                beregnetInntekt = 11000.0,
            )
        assertEquals(
            BehandlingsKategori.REFUSJON_LITEN_LOENN,
            finnBehandlingsKategori(inntektsmelding = inntektsmelding, speilRelatert = false, gjelderUtland = false),
        )
    }

    @Test
    fun vanlig_flyt_normal_lønn() {
        val inntektsmelding =
            mockInntektsmeldingSpino().copy(
                refusjon =
                    Refusjon(
                        beloepPrMnd = 17000.0,
                        opphoersdato = null,
                    ),
                beregnetInntekt = 17000.0,
            )
        assertEquals(
            BehandlingsKategori.REFUSJON_UTEN_DATO,
            finnBehandlingsKategori(inntektsmelding = inntektsmelding, speilRelatert = false, gjelderUtland = false),
        )
    }

    @Test
    fun bestrider_sykemelding() {
        val inntektsmelding =
            mockInntektsmeldingSpino()
                .copy(
                    refusjon =
                        Refusjon(
                            beloepPrMnd = 17000.0,
                            opphoersdato = null,
                        ),
                    beregnetInntekt = 17000.0,
                    begrunnelseRedusert = "BetvilerArbeidsufoerhet",
                )
        assertEquals(
            BehandlingsKategori.BESTRIDER_SYKEMELDING,
            finnBehandlingsKategori(inntektsmelding = inntektsmelding, speilRelatert = false, gjelderUtland = false),
        )
    }

    @Test
    fun speil_relatert() {
        val inntektsmelding =
            mockInntektsmeldingSpino().copy(
                refusjon =
                    Refusjon(
                        beloepPrMnd = 17000.0,
                        opphoersdato = null,
                    ),
                beregnetInntekt = 17000.0,
            )
        assertEquals(
            BehandlingsKategori.SPEIL_RELATERT,
            finnBehandlingsKategori(inntektsmelding = inntektsmelding, speilRelatert = true, gjelderUtland = false),
        )
        assertEquals(
            BehandlingsKategori.SPEIL_RELATERT,
            finnBehandlingsKategori(inntektsmelding = inntektsmelding, speilRelatert = true, gjelderUtland = true),
        )
    }

    @Test
    fun gjelder_utland() {
        val inntektsmelding =
            mockInntektsmeldingSpino().copy(
                refusjon =
                    Refusjon(
                        beloepPrMnd = 17000.0,
                        opphoersdato = null,
                    ),
                beregnetInntekt = 17000.0,
            )
        assertEquals(
            BehandlingsKategori.UTLAND,
            finnBehandlingsKategori(inntektsmelding = inntektsmelding, speilRelatert = false, gjelderUtland = true),
        )
    }

    @Test
    fun ikke_fravaer() {
        val inntektsmelding =
            mockInntektsmeldingSpino()
                .copy(
                    refusjon =
                        Refusjon(
                            beloepPrMnd = 17000.0,
                            opphoersdato = null,
                        ),
                    beregnetInntekt = 17000.0,
                    begrunnelseRedusert = "IkkeFravaer",
                )
        assertEquals(
            BehandlingsKategori.IKKE_FRAVAER,
            finnBehandlingsKategori(inntektsmelding = inntektsmelding, speilRelatert = false, gjelderUtland = false),
        )
    }

    @Test
    fun inntekt_null() {
        val inntektsmelding =
            mockInntektsmeldingSpino().copy(
                refusjon =
                    Refusjon(
                        beloepPrMnd = 17000.21,
                        opphoersdato = null,
                    ),
                beregnetInntekt = null,
            )
        assertEquals(
            BehandlingsKategori.REFUSJON_UTEN_DATO,
            finnBehandlingsKategori(inntektsmelding = inntektsmelding, speilRelatert = false, gjelderUtland = false),
        )
    }

    @Test
    fun refusjon_og_inntekt_null() {
        val inntektsmelding =
            mockInntektsmeldingSpino().copy(
                refusjon =
                    Refusjon(
                        beloepPrMnd = null,
                        opphoersdato = null,
                    ),
                beregnetInntekt = null,
            )
        assertEquals(
            BehandlingsKategori.IKKE_REFUSJON,
            finnBehandlingsKategori(inntektsmelding = inntektsmelding, speilRelatert = false, gjelderUtland = false),
        )
    }
}
