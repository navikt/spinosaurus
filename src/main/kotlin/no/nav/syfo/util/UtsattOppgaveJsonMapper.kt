package no.nav.syfo.util

import com.fasterxml.jackson.module.kotlin.readValue
import no.nav.syfo.utsattoppgave.UtsattOppgaveDTO

private val objectMapper = customObjectMapper()

object UtsattOppgaveJsonMapper {
    fun fromJson(json: String): UtsattOppgaveDTO = objectMapper.readValue(json)
}
