package no.nav.hag.spinosaurus.service.oppgave

import no.nav.hag.spinosaurus.domain.BehandlingsKategori
import no.nav.hag.spinosaurus.domain.inntektsmelding.Inntektsmelding
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Periode
import no.nav.helsearbeidsgiver.utils.pipe.orDefault
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.time.format.DateTimeFormatter

fun lagInntektsmeldingOppgaveBeskrivelse(
    behandlingsKategori: BehandlingsKategori,
    inntektsmelding: Inntektsmelding,
): String {
    val linjer =
        buildList {
            val kategori = behandlingsKategori.oppgaveBeskrivelse ?: behandlingsKategori.name
            add("Refusjon: ${inntektsmelding.formaterRefusjonTilJaNei()} | Kategori: $kategori")
            add("Inntektsmelding sykepenger")
            add("Utdrag av info, se vedlagt inntektsmelding (PDF) for full informasjon.")

            add("")
            if (inntektsmelding.inntektsdato != null) {
                add("Inntektsdato: ${inntektsmelding.inntektsdato.tilNorskFormat()}")
            }
            add("Arbeidsgiverperiode: ${inntektsmelding.arbeidsgiverperioder.tilKortFormat().orDefault("Ingen")}")

            add("")
            inntektsmelding.beregnetInntekt?.tilNorskFormat()?.let { add("Beregnet månedslønn: $it kr") }

            val refusjon = inntektsmelding.refusjon
            if (refusjon.beloepPrMnd != null) {
                add("Refusjon: ${refusjon.beloepPrMnd.tilNorskFormat()} kr/mnd")
                refusjon.opphoersdato?.tilNorskFormat()?.let { add("Refusjon opphører: $it") }
            } else {
                add("Ingen refusjon - utbetaling til bruker")
            }

            inntektsmelding.endringerIRefusjon.forEach { endring ->
                val beloep = endring.beloep.tilNorskFormat().let { "$it kr" }
                val dato = endring.endringsdato.tilNorskFormat().let { " fra $it" }
                add("Endring i refusjon: $beloep$dato")
            }

            if (inntektsmelding.begrunnelseRedusert.isNotEmpty()) {
                add("Begrunnelse redusert AGP: ${inntektsmelding.begrunnelseRedusert}")
            }

            inntektsmelding.opphørAvNaturalYtelse.forEach { opphoer ->
                val ytelse = opphoer.naturalytelse.name
                val beloep = opphoer.beloepPrMnd.tilNorskFormat().let { " ($it kr/mnd)" }
                val dato = opphoer.fom.tilNorskFormat().let { " fra $it" }
                add("Bortfall av naturalytelse: $ytelse$beloep$dato")
            }

            add("")
            add("Forespurt: ${if (inntektsmelding.forespurt) "Ja" else "Nei"}")
            if (inntektsmelding.nærRelasjon == true) add("Nær relasjon: Ja")
            if (inntektsmelding.harFlereArbeidsforhold) add("Flere arbeidsforhold: Ja")
        }

    return linjer.joinToString("\n")
}

private fun Inntektsmelding.formaterRefusjonTilJaNei(): String =
    when (refusjon.beloepPrMnd) {
        null -> {
            "Nei"
        }

        0.0 -> {
            if (endringerIRefusjon.isEmpty()) {
                "Nei"
            } else {
                "Ja (0 kr)"
            }
        }

        else -> {
            "Ja"
        }
    }

private val norskDatoFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")
private val inntektFormat =
    DecimalFormat(
        "#,##0.00",
        DecimalFormatSymbols().apply {
            groupingSeparator = ' '
            decimalSeparator = ','
        },
    )

private fun LocalDate.tilNorskFormat(): String = format(norskDatoFormat)

private fun List<Periode>.tilKortFormat(): String? =
    if (isEmpty()) {
        null
    } else {
        val skille =
            if (size == 1) {
                "-"
            } else {
                "- [...] -"
            }

        "${first().fom.tilNorskFormat()} $skille ${last().tom.tilNorskFormat()}"
    }

private fun Double.tilNorskFormat(): String =
    toBigDecimal()
        .setScale(2, RoundingMode.HALF_UP)
        .let(inntektFormat::format)
