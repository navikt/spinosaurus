package no.nav.hag.spinosaurus.recurring

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import no.nav.hag.spinosaurus.Metrikk
import no.nav.hag.spinosaurus.domain.BehandlingsKategori
import no.nav.hag.spinosaurus.domain.finnBehandlingsKategori
import no.nav.hag.spinosaurus.domain.inntektsmelding.Inntektsmelding
import no.nav.hag.spinosaurus.exception.OpprettOppgaveException
import no.nav.hag.spinosaurus.repository.Tilstand
import no.nav.hag.spinosaurus.repository.UtsattOppgaveEntitet
import no.nav.hag.spinosaurus.repository.UtsattOppgaveRepository
import no.nav.hag.spinosaurus.service.BehandlendeEnhetService
import no.nav.hag.spinosaurus.service.InntektsmeldingService
import no.nav.hag.spinosaurus.service.oppgave.OppgaveService
import no.nav.hag.spinosaurus.service.opprettOppgaveIGosys
import no.nav.hag.utils.bakgrunnsjobb.RecurringJob
import no.nav.helsearbeidsgiver.utils.log.MdcUtils
import org.slf4j.LoggerFactory
import kotlin.time.Duration.Companion.hours

class UtgaattOppgaveJobb(
    private val utsattOppgaveRepo: UtsattOppgaveRepository,
    private val oppgaveService: OppgaveService,
    private val behandlendeEnhetService: BehandlendeEnhetService,
    private val inntektsmeldingService: InntektsmeldingService,
    private val isPodLeader: () -> Boolean,
) : RecurringJob(6.hours, CoroutineScope(Dispatchers.IO)) {
    private val sikkerlogger = LoggerFactory.getLogger("tjenestekall")

    override fun doJob() {
        if (isPodLeader()) {
            MdcUtils.withCallIdAsUuid {
                logger.info("Finner alle utgåtte oppgaver")
                utsattOppgaveRepo
                    .hentUtgaatteOppgaver()
                    .forEach { oppgaveEntitet ->
                        val inntektsmelding = inntektsmeldingService.hentInntektsmelding(oppgaveEntitet.inntektsmeldingId)
                        if (inntektsmelding != null) {
                            oppdaterOppgave(oppgaveEntitet, inntektsmelding)
                        } else {
                            "Fant ikke inntektsmelding for utsatt oppgave: ${oppgaveEntitet.inntektsmeldingId}".also {
                                logger.error(it)
                                sikkerlogger.error(it)
                            }
                            return@forEach
                        }
                    }
            }
        }
    }

    private fun oppdaterOppgave(
        oppgaveEntitet: UtsattOppgaveEntitet,
        inntektsmelding: Inntektsmelding,
    ) {
        try {
            logger.info("Henter behandlende enhet for inntektsmelding: ${inntektsmelding.arkivRefereranse}")
            val gjelderUtland = behandlendeEnhetService.gjelderUtland(inntektsmelding.fnr)

            logger.info("Utleder behandlingskategori for inntektsmelding: ${inntektsmelding.arkivRefereranse}")
            val behandlingsKategori = finnBehandlingsKategori(inntektsmelding, false, gjelderUtland)

            if (behandlingsKategori != BehandlingsKategori.IKKE_FRAVAER) {
                logger.info("Skal opprette oppgave for inntektsmelding: ${inntektsmelding.arkivRefereranse}")

                val resultat = oppgaveService.opprettOppgaveIGosys(oppgaveEntitet, behandlingsKategori, inntektsmelding)

                logger.info(
                    "Oppgave opprettet i gosys pga timeout for inntektsmelding: ${inntektsmelding.arkivRefereranse}",
                )

                utsattOppgaveRepo.oppdaterGosysId(
                    inntektsmeldingId = oppgaveEntitet.inntektsmeldingId,
                    gosysOppgaveId = resultat.oppgaveId,
                    tilstand = Tilstand.OpprettetTimeout,
                    gjelderSpeil = false,
                    gjelderUtbetalingBruker = resultat.utbetalingBruker,
                )
            } else {
                "Skal ikke opprette oppgave ved timeout for inntektsmelding: ${inntektsmelding.arkivRefereranse}".also {
                    logger.info(it)
                    sikkerlogger.info("$it grunnet ${behandlingsKategori.name}")
                }

                utsattOppgaveRepo.oppdaterTilstandForkastet(oppgaveEntitet.inntektsmeldingId)
            }

            Metrikk.tellUtsattOppgaveOpprettTimeout()
        } catch (e: OpprettOppgaveException) {
            "Feilet ved opprettelse av oppgave ved timeout i gosys for inntektsmelding: ${inntektsmelding.arkivRefereranse}".also {
                logger.error(it, e)
                sikkerlogger.error(it, e)
            }
        } catch (e: Exception) {
            "Feilet ved opprettelse av oppgave ved timeout for inntektsmelding: ${inntektsmelding.arkivRefereranse}".also {
                logger.error(it)
                sikkerlogger.error(it, e)
            }
            throw e
        }
    }
}
