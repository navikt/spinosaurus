package no.nav.hag.spinosaurus

import no.nav.hag.spinosaurus.domain.inntektsmelding.AvsenderSystem
import no.nav.hag.spinosaurus.domain.inntektsmelding.EndringIRefusjon
import no.nav.hag.spinosaurus.domain.inntektsmelding.Inntektsmelding
import no.nav.hag.spinosaurus.domain.inntektsmelding.Kontaktinformasjon
import no.nav.hag.spinosaurus.domain.inntektsmelding.MottaksKanal
import no.nav.hag.spinosaurus.domain.inntektsmelding.Naturalytelse
import no.nav.hag.spinosaurus.domain.inntektsmelding.OpphoerAvNaturalytelse
import no.nav.hag.spinosaurus.domain.inntektsmelding.RapportertInntekt
import no.nav.hag.spinosaurus.domain.inntektsmelding.Refusjon
import no.nav.hag.spinosaurus.domain.inntektsmelding.SpinnInntektEndringAarsak
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.til
import no.nav.helsearbeidsgiver.utils.test.date.april
import no.nav.helsearbeidsgiver.utils.test.date.august
import no.nav.helsearbeidsgiver.utils.test.date.juli
import no.nav.helsearbeidsgiver.utils.test.date.mai
import no.nav.helsearbeidsgiver.utils.test.date.mars
import no.nav.helsearbeidsgiver.utils.test.date.september
import no.nav.helsearbeidsgiver.utils.test.wrapper.genererGyldig
import no.nav.helsearbeidsgiver.utils.wrapper.Fnr
import java.util.UUID

fun mockInntektsmeldingSpino(): Inntektsmelding =
    Inntektsmelding(
        fnr = Fnr.genererGyldig().toString(),
        aktorId = "aktør-123",
        arkivRefereranse = "ar-123",
        vedtaksperiodeId = UUID.randomUUID(),
        mottattDato = 4.mai.atTime(12, 13, 14),
        arsakTilInnsending = "Ingen årsak",
        arbeidsgiverOrgnummer = "arb-org-123",
        kontaktinformasjon =
            Kontaktinformasjon(
                navn = "Bowler",
                telefon = "81549300",
            ),
        arbeidsgiverperioder =
            listOf(
                29.mars til 2.april,
                6.april til 16.april,
            ),
        bruttoUtbetalt = 1200.0,
        begrunnelseRedusert = "Grunn til reduksjon",
        beregnetInntekt = 27_000.0,
        inntektsdato = 6.april,
        rapportertInntekt =
            RapportertInntekt(
                endringAarsakerData =
                    listOf(
                        SpinnInntektEndringAarsak(
                            aarsak = "Bonus",
                            gjelderFra = null,
                            bleKjent = null,
                            perioder = emptyList(),
                        ),
                        SpinnInntektEndringAarsak(
                            aarsak = "NyStilling",
                            gjelderFra = 15.mars,
                            bleKjent = null,
                            perioder = emptyList(),
                        ),
                    ),
            ),
        opphørAvNaturalYtelse =
            listOf(
                OpphoerAvNaturalytelse(
                    naturalytelse = Naturalytelse.BIL,
                    fom = 20.april,
                    beloepPrMnd = 4444.0,
                ),
                OpphoerAvNaturalytelse(
                    naturalytelse = Naturalytelse.TILSKUDDBARNEHAGEPLASS,
                    fom = 5.mai,
                    beloepPrMnd = 5555.0,
                ),
            ),
        refusjon =
            Refusjon(
                beloepPrMnd = 23_000.0,
                opphoersdato = null,
            ),
        endringerIRefusjon =
            listOf(
                EndringIRefusjon(
                    beloep = 10_000.0,
                    endringsdato = 1.juli,
                ),
                EndringIRefusjon(
                    beloep = 5000.0,
                    endringsdato = 1.august,
                ),
                EndringIRefusjon(
                    beloep = 0.0,
                    endringsdato = 1.september,
                ),
            ),
        mottaksKanal = MottaksKanal.NAV_NO,
        avsenderSystem =
            AvsenderSystem(
                navn = "NAV_NO",
                versjon = "1.2.3",
            ),
        forespurt = false,
        harFlereArbeidsforhold = false,
        arbeidsgiverPrivatFnr = "",
        arbeidsgiverPrivatAktørId = "",
        førsteFraværsdag = null,
        feriePerioder = emptyList(),
        gjenopptakelserNaturalYtelse = emptyList(),
        nærRelasjon = false,
    )
