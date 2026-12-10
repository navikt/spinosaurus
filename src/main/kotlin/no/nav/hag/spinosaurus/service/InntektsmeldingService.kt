package no.nav.hag.spinosaurus.service

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonObject
import no.nav.hag.spinosaurus.api.InntektsmeldingRefusjonskrav
import no.nav.hag.spinosaurus.domain.inntektsmelding.Inntektsmelding
import no.nav.hag.spinosaurus.mapping.tilRefusjonskrav
import no.nav.hag.spinosaurus.repository.InntektsmeldingEntitet
import no.nav.hag.spinosaurus.repository.InntektsmeldingRepository
import no.nav.helsearbeidsgiver.utils.json.fromJson
import no.nav.helsearbeidsgiver.utils.json.toJson
import java.util.UUID
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Inntektsmelding as InntektsmeldingFraSimba

class InntektsmeldingService(
    private val repository: InntektsmeldingRepository,
) {
    fun hentInntektsmelding(inntektsmeldingId: UUID): Inntektsmelding? =
        hentInntektsmeldinger(setOf(inntektsmeldingId))
            .entries
            .firstOrNull()
            ?.value

    fun lagreBehandling(
        inntektsmeldingFraSimba: InntektsmeldingFraSimba,
        aktoerId: String,
        journalpostId: String,
        inntektsmeldingJson: String,
    ) {
        val dto =
            InntektsmeldingEntitet(
                inntektsmeldingId = inntektsmeldingFraSimba.id,
                fnr = inntektsmeldingFraSimba.sykmeldt.fnr,
                aktoerId = aktoerId,
                data = inntektsmeldingJson,
            )

        repository.lagreInntektsmelding(
            im = dto,
            journalpostId = journalpostId,
            orgnr = inntektsmeldingFraSimba.avsender.orgnr.verdi,
            behandlet = inntektsmeldingFraSimba.mottatt.toLocalDateTime(),
        )
    }

    fun hentRefusjonskrav(inntektsmeldingIder: Set<UUID>): List<InntektsmeldingRefusjonskrav> =
        hentInntektsmeldinger(inntektsmeldingIder)
            .map { (inntektsmeldingId, inntektsmelding) ->
                InntektsmeldingRefusjonskrav(
                    inntektsmeldingId = inntektsmeldingId,
                    refusjonskrav =
                        tilRefusjonskrav(
                            refusjon = inntektsmelding.refusjon,
                            endringerIRefusjon = inntektsmelding.endringerIRefusjon,
                            inntektsmeldingId = inntektsmeldingId.toString(),
                        ),
                )
            }

    private fun hentInntektsmeldinger(inntektsmeldingIder: Set<UUID>): Map<UUID, Inntektsmelding> =
        repository.hentInntektsmeldinger(inntektsmeldingIder).associate {
            // Fnr og aktør-ID kan henholdsvis være tom streng og 'null' i 'data', men verdiene er alltid tilstede i egne kolonner
            val inntektsmelding =
                it.data
                    .fromJson(JsonElement.serializer())
                    .jsonObject
                    .plus(Inntektsmelding::aktorId.name to it.aktoerId.toJson())
                    .toJson()
                    .fromJson(Inntektsmelding.serializer())
                    .copy(fnr = it.fnr.verdi)

            it.inntektsmeldingId to inntektsmelding
        }
}
