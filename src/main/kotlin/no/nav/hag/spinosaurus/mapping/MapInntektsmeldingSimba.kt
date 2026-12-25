package no.nav.hag.spinosaurus.mapping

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
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Bonus
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Feilregistrert
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Ferie
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Ferietrekk
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Inntekt
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.InntektEndringAarsak
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Kanal
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.NyStilling
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.NyStillingsprosent
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Nyansatt
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Permisjon
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Permittering
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.RefusjonEndring
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Sykefravaer
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Tariffendring
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.VarigLoennsendring
import no.nav.helsearbeidsgiver.utils.pipe.orDefault
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Inntektsmelding as InntektsmeldingV1
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Naturalytelse as NaturalytelseV1
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Refusjon as RefusjonV1

object Avsender {
    const val NAV_NO = "NAV_NO"
    const val NAV_NO_SELVBESTEMT = NAV_NO + "_SELVBESTEMT"
}

fun mapInntektsmelding(
    aktoerId: String,
    journalpostId: String,
    im: InntektsmeldingV1,
): Inntektsmelding =
    Inntektsmelding(
        fnr = im.sykmeldt.fnr.verdi,
        aktorId = aktoerId,
        arkivRefereranse = "im_$journalpostId",
        vedtaksperiodeId = im.vedtaksperiodeId,
        mottattDato = im.mottatt.toLocalDateTime(),
        arsakTilInnsending = im.aarsakInnsending.name,
        // Avsender
        arbeidsgiverOrgnummer = im.avsender.orgnr.verdi,
        kontaktinformasjon = im.avsender.let { Kontaktinformasjon(it.navn, it.tlf) },
        // Arbeidsgiverperiode
        arbeidsgiverperioder = im.agp?.perioder.orEmpty(),
        bruttoUtbetalt = im.agp?.redusertLoennIAgp?.beloep,
        begrunnelseRedusert =
            im.agp
                ?.redusertLoennIAgp
                ?.begrunnelse
                ?.name
                .orEmpty(),
        // Inntekt
        beregnetInntekt = im.inntekt?.beloep,
        inntektsdato = im.inntekt?.inntektsdato,
        rapportertInntekt = im.inntekt?.tilRapportertInntekt(),
        // Naturalytelse
        opphørAvNaturalYtelse = im.naturalytelser.map(NaturalytelseV1::tilNaturalytelse),
        // Refusjon
        refusjon = im.refusjon.tilRefusjon(),
        endringerIRefusjon =
            im.refusjon
                ?.endringer
                ?.map(RefusjonEndring::tilEndringIRefusjon)
                .orEmpty(),
        // Inntektsmeldingstype
        mottaksKanal = im.type.kanal.tilMottakskanal(),
        avsenderSystem = im.type.tilAvsenderSystem(),
        forespurt = im.type is InntektsmeldingV1.Type.Forespurt || im.type is InntektsmeldingV1.Type.ForespurtEkstern,
        harFlereArbeidsforhold = im.type.harFlereArbeidsforhold(),
        // Resterende felter brukes ikke lenger
        arbeidsgiverPrivatFnr = null,
        arbeidsgiverPrivatAktørId = null,
        // Spleis trenger ikke denne datoen lenger for IM-er fra nav.no, da de utleder den selv
        førsteFraværsdag = null,
        feriePerioder = emptyList(),
        gjenopptakelserNaturalYtelse = emptyList(),
        nærRelasjon = false,
    )

private fun NaturalytelseV1.tilNaturalytelse(): OpphoerAvNaturalytelse =
    OpphoerAvNaturalytelse(
        naturalytelse = naturalytelse.name.let(Naturalytelse::valueOf),
        fom = sluttdato,
        beloepPrMnd = verdiBeloep,
    )

private fun Inntekt.tilRapportertInntekt(): RapportertInntekt =
    RapportertInntekt(
        endringAarsakerData = endringAarsaker.map { it.tilSpinnInntektEndringAarsak() },
    )

private fun RefusjonV1?.tilRefusjon(): Refusjon =
    Refusjon(
        beloepPrMnd = this?.beloepPerMaaned.orDefault(0.0),
    )

private fun RefusjonEndring.tilEndringIRefusjon(): EndringIRefusjon =
    EndringIRefusjon(
        beloep = beloep,
        endringsdato = startdato,
    )

private fun InntektEndringAarsak.tilSpinnInntektEndringAarsak(): SpinnInntektEndringAarsak =
    when (this) {
        is Bonus -> SpinnInntektEndringAarsak(aarsak = "Bonus")
        is Feilregistrert -> SpinnInntektEndringAarsak(aarsak = "Feilregistrert")
        is Ferie -> SpinnInntektEndringAarsak(aarsak = "Ferie", perioder = ferier)
        is Ferietrekk -> SpinnInntektEndringAarsak(aarsak = "Ferietrekk")
        is NyStilling -> SpinnInntektEndringAarsak(aarsak = "NyStilling", gjelderFra = gjelderFra)
        is NyStillingsprosent -> SpinnInntektEndringAarsak(aarsak = "NyStillingsprosent", gjelderFra = gjelderFra)
        is Nyansatt -> SpinnInntektEndringAarsak(aarsak = "Nyansatt")
        is Permisjon -> SpinnInntektEndringAarsak(aarsak = "Permisjon", perioder = permisjoner)
        is Permittering -> SpinnInntektEndringAarsak(aarsak = "Permittering", perioder = permitteringer)
        is Sykefravaer -> SpinnInntektEndringAarsak(aarsak = "Sykefravaer", perioder = sykefravaer)
        is Tariffendring -> SpinnInntektEndringAarsak(aarsak = "Tariffendring", gjelderFra = gjelderFra, bleKjent = bleKjent)
        is VarigLoennsendring -> SpinnInntektEndringAarsak(aarsak = "VarigLonnsendring", gjelderFra = gjelderFra)
    }

private fun Kanal.tilMottakskanal(): MottaksKanal =
    when (this) {
        Kanal.NAV_NO -> MottaksKanal.NAV_NO
        Kanal.HR_SYSTEM_API -> MottaksKanal.HR_SYSTEM_API
    }

private fun InntektsmeldingV1.Type.tilAvsenderSystem(): AvsenderSystem {
    val avsenderSystemNavn =
        when (this) {
            is InntektsmeldingV1.Type.ForespurtEkstern -> avsenderSystem.navn

            is InntektsmeldingV1.Type.Forespurt -> Avsender.NAV_NO

            is InntektsmeldingV1.Type.Selvbestemt,
            is InntektsmeldingV1.Type.Fisker,
            is InntektsmeldingV1.Type.UtenArbeidsforhold,
            is InntektsmeldingV1.Type.Behandlingsdager,
            -> Avsender.NAV_NO_SELVBESTEMT
        }

    return AvsenderSystem(avsenderSystemNavn, avsenderSystem.versjon)
}
