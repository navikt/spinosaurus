package no.nav.hag.spinosaurus.json

import com.fasterxml.jackson.module.kotlin.readValue
import no.nav.hag.spinosaurus.repository.UtsattOppgaveDTO

private val objectMapper = customObjectMapper()

object UtsattOppgaveJsonMapper {
    fun fromJson(json: String): UtsattOppgaveDTO = objectMapper.readValue(json)
}
