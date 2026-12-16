package no.nav.hag.spinosaurus.recurring

import no.nav.hag.spinosaurus.repository.UtsattOppgaveDTO
import no.nav.hag.spinosaurus.service.UtsattOppgaveService
import no.nav.hag.utils.bakgrunnsjobb.Bakgrunnsjobb
import no.nav.hag.utils.bakgrunnsjobb.BakgrunnsjobbProsesserer
import no.nav.helsearbeidsgiver.utils.json.fromJson
import no.nav.helsearbeidsgiver.utils.log.MdcUtils
import no.nav.helsearbeidsgiver.utils.log.logger

/** En bakgrunnsjobb som tar feilede meldinger ang utsatt oppgave og prøver å prosessere dem på nytt. */
class FeiletUtsattOppgaveMeldingProsessor(
    private val utsattOppgaveService: UtsattOppgaveService,
) : BakgrunnsjobbProsesserer {
    private val logger = this.logger()

    override val type: String get() = JOB_TYPE

    companion object {
        const val JOB_TYPE = "feilet-utsatt-oppgave"
    }

    override fun prosesser(jobb: Bakgrunnsjobb) {
        MdcUtils.withCallId {
            val utsattOppgaveOppdatering = jobb.data.fromJson(UtsattOppgaveDTO.serializer())

            logger.info("Prosesserer inntekstmelding ${utsattOppgaveOppdatering.dokumentId}")
            utsattOppgaveService.behandleUtsattOppgave(
                utsattOppgaveOppdatering.dokumentId,
                utsattOppgaveOppdatering.oppdateringstype,
                utsattOppgaveOppdatering.timeout,
            )
        }
    }
}
