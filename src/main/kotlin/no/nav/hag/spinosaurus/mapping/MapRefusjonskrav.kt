package no.nav.hag.spinosaurus.mapping

import no.nav.hag.spinosaurus.domain.inntektsmelding.EndringIRefusjon
import no.nav.hag.spinosaurus.domain.inntektsmelding.Refusjon
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.RefusjonEndring
import no.nav.helsearbeidsgiver.utils.log.logger
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Refusjon as RefusjonSimba

fun tilRefusjonskrav(
    refusjon: Refusjon,
    endringerIRefusjon: List<EndringIRefusjon>,
    inntektsmeldingId: String,
): RefusjonSimba? {
    val beloepPerMaaned = refusjon.beloepPrMnd ?: return null

    val refusjonsendringer =
        endringerIRefusjon.map { endring ->
            RefusjonEndring(endring.beloep, endring.endringsdato)
        }

    val refusjonsopphoer = refusjon.opphoersdato?.let { RefusjonEndring(0.0, it) }

    return RefusjonSimba(
        beloepPerMaaned = beloepPerMaaned,
        endringer =
            refusjonsendringer
                .adderHvisIkkeKollisjon(refusjonsopphoer) {
                    "refusjonskrav".logger().warn(
                        "Opphørsdato ${refusjonsopphoer?.startdato} kolliderer med refusjonsendring for inntektsmelding $inntektsmeldingId. " +
                            "Opphørsdato ignoreres og refusjonsendring beholdes.",
                    )
                }.sortedBy { it.startdato },
    )
}

private fun List<RefusjonEndring>.adderHvisIkkeKollisjon(
    refusjonsendring: RefusjonEndring?,
    hvisKollisjon: () -> Unit,
): List<RefusjonEndring> =
    when {
        refusjonsendring == null -> this
        any { it.startdato == refusjonsendring.startdato } -> this.also { hvisKollisjon() }
        else -> this + refusjonsendring
    }
