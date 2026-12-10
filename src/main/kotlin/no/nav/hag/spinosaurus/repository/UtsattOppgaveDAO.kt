package no.nav.hag.spinosaurus.repository

import no.nav.helsearbeidsgiver.utils.log.logger
import java.time.LocalDateTime

class UtsattOppgaveDAO(
    private val utsattOppgaveRepository: UtsattOppgaveRepository,
) {
    private val logger = logger()

    fun opprett(oppgave: UtsattOppgaveEntitet): Int = utsattOppgaveRepository.opprett(oppgave).id

    fun finn(id: String) = utsattOppgaveRepository.findByInntektsmeldingId(id)

    fun oppdater(oppgave: UtsattOppgaveEntitet) {
        utsattOppgaveRepository.oppdater(oppgave)
    }

    fun finnAlleUtgaatteOppgaver(): List<UtsattOppgaveEntitet> =
        utsattOppgaveRepository
            .findUtsattOppgaveEntitetByTimeoutBeforeAndTilstandEquals(LocalDateTime.now(), Tilstand.Utsatt)
            .also { logger.info("Fant ${it.size} utsatte oppgaver som har timet ut hvor vi skal opprette en oppgave i gosys") }
}
