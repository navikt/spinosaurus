package no.nav.syfo.util

import com.fasterxml.jackson.module.kotlin.readValue
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import no.nav.helsearbeidsgiver.utils.json.fromJson
import no.nav.helsearbeidsgiver.utils.json.toJson
import no.nav.helsearbeidsgiver.utils.wrapper.Fnr
import no.nav.syfo.domain.inntektsmelding.Inntektsmelding
import no.nav.syfo.utsattoppgave.UtsattOppgaveDTO

private val objectMapper = customObjectMapper()

object InntektsmeldingJsonMapper {
    fun toJson(inntektsmelding: Inntektsmelding): String = objectMapper.writeValueAsString(inntektsmelding)

    // Aktør-ID kan være 'null' i 'json', men 'aktoerId' (fra egen kolonne) har alltid verdi
    fun fromJson(
        json: String,
        fnr: Fnr,
        aktoerId: String,
    ): Inntektsmelding =
        json
            .fromJson(JsonElement.serializer())
            .jsonObject
            .plus(Inntektsmelding::aktorId.name to aktoerId.toJson())
            .let(::JsonObject)
            .toString()
            .let { objectMapper.readValue<Inntektsmelding>(it) }
            .copy(
                fnr = fnr.verdi,
            )
}

object UtsattOppgaveJsonMapper {
    fun fromJson(json: String): UtsattOppgaveDTO = objectMapper.readValue(json)
}
