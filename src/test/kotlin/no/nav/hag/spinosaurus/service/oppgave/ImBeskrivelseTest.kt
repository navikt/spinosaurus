package no.nav.hag.spinosaurus.service.oppgave

import no.nav.hag.spinosaurus.client.oppgave.lagInntektsmeldingOppgaveBeskrivelse
import no.nav.hag.spinosaurus.domain.BehandlingsKategori
import no.nav.hag.spinosaurus.domain.inntektsmelding.Refusjon
import no.nav.hag.spinosaurus.mockInntektsmelding
import no.nav.hag.spinosaurus.mockInntektsmeldingSpino
import no.nav.hag.spinosaurus.mockTilSpinoInntektsmelding
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.RefusjonEndring
import no.nav.helsearbeidsgiver.utils.test.date.januar
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Refusjon as simbaRefusjon

class ImBeskrivelseTest {
    @Test
    fun `beskrivelse med refusjon`() {
        val inntektsmelding = mockInntektsmeldingSpino()

        val forventet =
            """
            Refusjon: Ja | Kategori: Utbetaling til bruker
            Inntektsmelding sykepenger
            Utdrag av info, se vedlagt inntektsmelding (PDF) for full informasjon.

            Inntektsdato: 06.04.2018
            Arbeidsgiverperiode: 29.03.2018 - [...] - 16.04.2018

            Beregnet månedslønn: 27 000,00 kr
            Refusjon: 23 000,00 kr/mnd
            Endring i refusjon: 10 000,00 kr fra 01.07.2018
            Endring i refusjon: 5 000,00 kr fra 01.08.2018
            Endring i refusjon: 0,00 kr fra 01.09.2018
            Begrunnelse redusert AGP: Grunn til reduksjon
            Bortfall av naturalytelse: BIL (4 444,00 kr/mnd) fra 20.04.2018
            Bortfall av naturalytelse: TILSKUDDBARNEHAGEPLASS (5 555,00 kr/mnd) fra 05.05.2018

            Forespurt: Nei
            """.trimIndent()

        assertEquals(
            forventet,
            lagInntektsmeldingOppgaveBeskrivelse(BehandlingsKategori.REFUSJON_MED_DATO, inntektsmelding),
        )
    }

    @Test
    fun `beskrivelse med refusjon 0 kr`() {
        val inntektsmelding = mockInntektsmeldingSpino().copy(refusjon = Refusjon(beloepPrMnd = 0.0))
        val beskrivelse = lagInntektsmeldingOppgaveBeskrivelse(BehandlingsKategori.REFUSJON_MED_DATO, inntektsmelding)
        assert(beskrivelse.contains("Refusjon: Ja (0 kr) | "))
    }

    @Test
    fun `beskrivelse med refusjon Nei når mappet fra simba im`() {
        val simbaIM = mockInntektsmelding().copy(refusjon = null)
        val inntektsmelding = mockTilSpinoInntektsmelding(im = simbaIM)
        val beskrivelse = lagInntektsmeldingOppgaveBeskrivelse(BehandlingsKategori.REFUSJON_MED_DATO, inntektsmelding)
        assert(beskrivelse.contains("Refusjon: Nei | "))
    }

    @Test
    fun `beskrivelse med refusjon Ja når mappet fra simba im med refusjon endringer`() {
        val refusjon = simbaRefusjon(0.0, listOf(RefusjonEndring(1.0, 12.januar(2025))))
        val simbaIM = mockInntektsmelding().copy(refusjon = refusjon)
        val inntektsmelding = mockTilSpinoInntektsmelding(im = simbaIM)
        val beskrivelse = lagInntektsmeldingOppgaveBeskrivelse(BehandlingsKategori.REFUSJON_MED_DATO, inntektsmelding)
        assert(beskrivelse.contains("Refusjon: Ja (0 kr) | "))
    }

    @Test
    fun `beskrivelse uten refusjon`() {
        val inntektsmelding =
            mockInntektsmeldingSpino().copy(
                arbeidsgiverperioder = emptyList(),
                refusjon = Refusjon(),
                endringerIRefusjon = emptyList(),
                opphørAvNaturalYtelse = emptyList(),
                begrunnelseRedusert = "",
                forespurt = true,
                nærRelasjon = true,
                harFlereArbeidsforhold = true,
            )

        val forventet =
            """
            Refusjon: Nei | Kategori: Bestrider sykmelding
            Inntektsmelding sykepenger
            Utdrag av info, se vedlagt inntektsmelding (PDF) for full informasjon.

            Inntektsdato: 06.04.2018
            Arbeidsgiverperiode: Ingen

            Beregnet månedslønn: 27 000,00 kr
            Ingen refusjon - utbetaling til bruker

            Forespurt: Ja
            Nær relasjon: Ja
            Flere arbeidsforhold: Ja
            """.trimIndent()

        assertEquals(
            forventet,
            lagInntektsmeldingOppgaveBeskrivelse(BehandlingsKategori.BESTRIDER_SYKEMELDING, inntektsmelding),
        )
    }
}
