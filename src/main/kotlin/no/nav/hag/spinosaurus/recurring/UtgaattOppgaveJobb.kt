package no.nav.hag.spinosaurus.recurring

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import no.nav.hag.spinosaurus.Log
import no.nav.hag.spinosaurus.service.Handling
import no.nav.hag.spinosaurus.service.UtsattOppgaveService
import no.nav.hag.utils.bakgrunnsjobb.RecurringJob
import no.nav.helsearbeidsgiver.utils.log.MdcUtils
import no.nav.helsearbeidsgiver.utils.log.sikkerLogger
import kotlin.time.Duration.Companion.hours

class UtgaattOppgaveJobb(
    private val utsattOppgaveService: UtsattOppgaveService,
    private val isPodLeader: () -> Boolean,
) : RecurringJob(6.hours, CoroutineScope(Dispatchers.IO)) {
    private val sikkerLogger = sikkerLogger()

    override fun doJob() {
        if (isPodLeader()) {
            MdcUtils.withCallIdAsUuid {
                "Finner alle utgåtte oppgaver.".also {
                    logger.info(it)
                    sikkerLogger.info(it)
                }

                utsattOppgaveService
                    .hentUtgaatteOppgaver()
                    .forEach { oppgave ->
                        MdcUtils.withLogFields(
                            Log.klasse(this),
                            Log.inntektsmeldingId(oppgave.inntektsmeldingId),
                        ) {
                            utsattOppgaveService.behandle(oppgave, Handling.OpprettGosysTimeout)
                        }
                    }
            }
        }
    }
}
