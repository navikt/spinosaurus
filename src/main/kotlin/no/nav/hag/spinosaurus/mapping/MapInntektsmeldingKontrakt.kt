package no.nav.hag.spinosaurus.mapping

import no.nav.hag.kontrakt.inntektsmelding.Arbeidsgivertype
import no.nav.hag.kontrakt.inntektsmelding.ArsakTilInnsending
import no.nav.hag.kontrakt.inntektsmelding.EndringIRefusjon
import no.nav.hag.kontrakt.inntektsmelding.Format
import no.nav.hag.kontrakt.inntektsmelding.GjenopptakelseNaturalytelse
import no.nav.hag.kontrakt.inntektsmelding.InntektEndringAarsak
import no.nav.hag.kontrakt.inntektsmelding.MottaksKanal
import no.nav.hag.kontrakt.inntektsmelding.OpphoerAvNaturalytelse
import no.nav.hag.kontrakt.inntektsmelding.Periode
import no.nav.hag.kontrakt.inntektsmelding.Refusjon
import no.nav.hag.kontrakt.inntektsmelding.Status
import no.nav.hag.spinosaurus.domain.inntektsmelding.AvsenderSystem
import no.nav.hag.spinosaurus.domain.inntektsmelding.Inntektsmelding
import no.nav.hag.spinosaurus.domain.inntektsmelding.Naturalytelse
import no.nav.hag.spinosaurus.domain.inntektsmelding.SpinnInntektEndringAarsak
import no.nav.helsearbeidsgiver.utils.log.logger
import java.util.UUID
import no.nav.hag.kontrakt.inntektsmelding.AvsenderSystem as AvsenderSystemKontrakt
import no.nav.hag.kontrakt.inntektsmelding.Inntektsmelding as InntektsmeldingKontrakt
import no.nav.hag.kontrakt.inntektsmelding.Naturalytelse as NaturalytelseKontrakt
import no.nav.hag.spinosaurus.domain.inntektsmelding.MottaksKanal as Kanal

private val logger = "MapInntektsmeldingKontrakt".logger()

fun mapInntektsmeldingKontrakt(
    arbeidstakerAktoerId: String,
    inntektsmeldingId: UUID,
    inntektsmelding: Inntektsmelding,
): InntektsmeldingKontrakt =
    InntektsmeldingKontrakt(
        inntektsmeldingId = inntektsmeldingId.toString(),
        vedtaksperiodeId = inntektsmelding.vedtaksperiodeId,
        arbeidstakerFnr = inntektsmelding.fnr,
        arbeidstakerAktorId = arbeidstakerAktoerId,
        virksomhetsnummer = inntektsmelding.arbeidsgiverOrgnummer,
        arbeidsgiverFnr = inntektsmelding.arbeidsgiverPrivatFnr,
        arbeidsgiverAktorId = inntektsmelding.arbeidsgiverPrivatAktørId,
        arbeidsgivertype = mapArbeidsgivertype(inntektsmelding),
        arbeidsgiverperioder = mapArbeidsgiverperioder(inntektsmelding),
        beregnetInntekt = inntektsmelding.beregnetInntekt?.toBigDecimal(),
        inntektsdato = inntektsmelding.inntektsdato,
        refusjon = mapRefusjon(inntektsmelding),
        endringIRefusjoner = mapEndringIRefusjon(inntektsmelding),
        opphoerAvNaturalytelser = mapOpphoerAvNaturalytelser(inntektsmelding),
        gjenopptakelseNaturalytelser = mapGjenopptakelseAvNaturalytelser(inntektsmelding),
        status = mapStatus(inntektsmelding),
        arkivreferanse = inntektsmelding.arkivRefereranse,
        ferieperioder = mapFerieperioder(inntektsmelding),
        foersteFravaersdag = inntektsmelding.førsteFraværsdag,
        mottattDato = inntektsmelding.mottattDato,
        begrunnelseForReduksjonEllerIkkeUtbetalt = inntektsmelding.begrunnelseRedusert,
        bruttoUtbetalt = inntektsmelding.bruttoUtbetalt?.toBigDecimal(),
        innsenderFulltNavn = inntektsmelding.kontaktinformasjon.navn.orEmpty(),
        innsenderTelefon = inntektsmelding.kontaktinformasjon.telefon.orEmpty(),
        naerRelasjon = inntektsmelding.nærRelasjon,
        avsenderSystem = mapAvsenderSystem(inntektsmelding.avsenderSystem),
        inntektEndringAarsaker =
            inntektsmelding.rapportertInntekt
                ?.endringAarsakerData
                .orEmpty()
                .map { it.tilInntektEndringAarsak() },
        arsakTilInnsending = konverterArsakTilInnsending(inntektsmelding.arsakTilInnsending),
        mottaksKanal = inntektsmelding.mottaksKanal.konverterMottakskanal(),
        format = inntektsmelding.mottaksKanal.utledFormat(),
        forespurt = inntektsmelding.forespurt,
        harFlereArbeidsforhold = inntektsmelding.harFlereArbeidsforhold,
    )

private fun konverterArsakTilInnsending(arsakTilInnsending: String): ArsakTilInnsending =
    try {
        ArsakTilInnsending.valueOf(arsakTilInnsending)
    } catch (_: IllegalArgumentException) {
        logger.error("Ugyldig verdi for årsakTilInnsending: $arsakTilInnsending, returnerer ${ArsakTilInnsending.Ny}")
        ArsakTilInnsending.Ny
    }

private fun Kanal.konverterMottakskanal(): MottaksKanal =
    when (this) {
        Kanal.NAV_NO -> MottaksKanal.NAV_NO
        Kanal.HR_SYSTEM_API -> MottaksKanal.HR_SYSTEM_API
        Kanal.ALTINN -> MottaksKanal.ALTINN
    }

private fun Kanal.utledFormat(): Format =
    when (this) {
        Kanal.ALTINN -> Format.Inntektsmelding
        else -> Format.Arbeidsgiveropplysninger
    }

private fun SpinnInntektEndringAarsak.tilInntektEndringAarsak(): InntektEndringAarsak =
    InntektEndringAarsak(
        aarsak = aarsak,
        perioder = perioder?.map { Periode(it.fom, it.tom) },
        gjelderFra = gjelderFra,
        bleKjent = bleKjent,
    )

private fun mapFerieperioder(inntektsmelding: Inntektsmelding): List<Periode> = inntektsmelding.feriePerioder.map { p -> Periode(p.fom, p.tom) }

private fun mapStatus(inntektsmelding: Inntektsmelding): Status =
    if (
        inntektsmelding.arbeidsgiverOrgnummer.isNullOrEmpty() xor
        inntektsmelding.arbeidsgiverPrivatFnr.isNullOrEmpty()
    ) {
        Status.GYLDIG
    } else {
        Status.MANGELFULL
    }

fun mapArbeidsgiverperioder(inntektsmelding: Inntektsmelding): List<Periode> = inntektsmelding.arbeidsgiverperioder.map { p -> Periode(p.fom, p.tom) }

fun mapArbeidsgivertype(inntektsmelding: Inntektsmelding): Arbeidsgivertype {
    if (inntektsmelding.arbeidsgiverOrgnummer.isNullOrEmpty()) {
        return Arbeidsgivertype.PRIVAT
    }
    return Arbeidsgivertype.VIRKSOMHET
}

private fun mapGjenopptakelseAvNaturalytelser(inntektsmelding: Inntektsmelding): List<GjenopptakelseNaturalytelse> =
    inntektsmelding.gjenopptakelserNaturalYtelse.map { gjenopptakelse ->
        GjenopptakelseNaturalytelse(
            mapNaturalytelseType(gjenopptakelse.naturalytelse),
            gjenopptakelse.fom,
            gjenopptakelse.beloepPrMnd.toBigDecimal(),
        )
    }

private fun mapOpphoerAvNaturalytelser(inntektsmelding: Inntektsmelding): List<OpphoerAvNaturalytelse> =
    inntektsmelding.opphørAvNaturalYtelse.map { opphoer ->
        OpphoerAvNaturalytelse(
            mapNaturalytelseType(opphoer.naturalytelse),
            opphoer.fom,
            opphoer.beloepPrMnd.toBigDecimal(),
        )
    }

private fun mapEndringIRefusjon(inntektsmelding: Inntektsmelding): List<EndringIRefusjon> =
    inntektsmelding.endringerIRefusjon.map { endring -> EndringIRefusjon(endring.endringsdato, endring.beloep.toBigDecimal()) }

private fun mapRefusjon(inntektsmelding: Inntektsmelding): Refusjon =
    Refusjon(inntektsmelding.refusjon.beloepPrMnd?.toBigDecimal(), inntektsmelding.refusjon.opphoersdato)

private fun mapNaturalytelseType(naturalytelseType: Naturalytelse?): NaturalytelseKontrakt =
    naturalytelseType?.let { naturalytelse ->
        if (NaturalytelseKontrakt.entries.map { it.name }.contains(
                naturalytelse.name,
            )
        ) {
            NaturalytelseKontrakt.valueOf(naturalytelse.name)
        } else {
            NaturalytelseKontrakt.ANNET
        }
    }
        ?: NaturalytelseKontrakt.ANNET

private fun mapAvsenderSystem(avsenderSystem: AvsenderSystem): AvsenderSystemKontrakt =
    AvsenderSystemKontrakt(
        navn = avsenderSystem.navn,
        versjon = avsenderSystem.versjon,
    )
