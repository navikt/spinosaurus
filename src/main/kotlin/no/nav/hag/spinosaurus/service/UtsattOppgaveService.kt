package no.nav.hag.spinosaurus.service

import kotlinx.coroutines.runBlocking
import no.nav.hag.spinosaurus.Metrikk
import no.nav.hag.spinosaurus.domain.BehandlingsKategori
import no.nav.hag.spinosaurus.domain.OppgaveResultat
import no.nav.hag.spinosaurus.domain.finnBehandlingsKategori
import no.nav.hag.spinosaurus.domain.inntektsmelding.Inntektsmelding
import no.nav.hag.spinosaurus.repository.OppdateringstypeDTO
import no.nav.hag.spinosaurus.repository.Tilstand
import no.nav.hag.spinosaurus.repository.UtsattOppgaveEntitet
import no.nav.hag.spinosaurus.repository.UtsattOppgaveRepository
import no.nav.hag.spinosaurus.repository.erSpeilRelatert
import no.nav.hag.spinosaurus.service.oppgave.OppgaveService
import no.nav.helsearbeidsgiver.utils.log.logger
import no.nav.helsearbeidsgiver.utils.log.sikkerLogger
import no.nav.helsearbeidsgiver.utils.wrapper.Fnr
import java.time.LocalDateTime
import java.util.UUID

class UtsattOppgaveService(
    private val utsattOppgaveRepo: UtsattOppgaveRepository,
    private val oppgaveService: OppgaveService,
    private val behandlendeEnhetService: BehandlendeEnhetService,
    private val inntektsmeldingService: InntektsmeldingService,
) {
    private val logger = this.logger()
    private val sikkerlogger = sikkerLogger()

    fun opprett(
        inntektsmeldingId: UUID,
        journalpostId: String,
        fnr: Fnr,
        aktorId: String,
        timeout: LocalDateTime,
    ) {
        utsattOppgaveRepo.opprett(
            inntektsmeldingId = inntektsmeldingId,
            journalpostId = journalpostId,
            fnr = fnr,
            aktoerId = aktorId,
            timeout = timeout,
        )
    }

    fun prosesser(oppdatering: OppgaveOppdatering) {
        val oppgave = utsattOppgaveRepo.hentOppgave(oppdatering.id)
        if (oppgave == null) {
            Metrikk.tellUtsattOppgaveUkjent()
            logger.info("Mottok oppdatering på en ukjent oppgave for id: ${oppdatering.id}")
            return
        }
        logger.debug("Fant oppgave for inntektsmelding: ${oppgave.inntektsmeldingId} med tilstand: ${oppgave.tilstand.name}")
        val gjelderSpeil = oppdatering.oppdateringstype.erSpeilRelatert()

        when (oppgave.tilstand to oppdatering.handling) {
            (Tilstand.Utsatt to Handling.Utsett) -> {
                oppdatering.timeout ?: error("Timeout på utsettelse mangler for inntektsmelding: ${oppgave.inntektsmeldingId}")

                utsattOppgaveRepo.oppdaterTimeout(oppgave.inntektsmeldingId, oppdatering.timeout)

                Metrikk.tellUtsattOppgaveUtsett()
                logger.debug("Oppdaterte timeout på inntektsmelding: ${oppgave.inntektsmeldingId} til ${oppdatering.timeout}")
            }

            (Tilstand.Utsatt to Handling.Forkast) -> {
                utsattOppgaveRepo.oppdaterTilstandForkastet(oppgave.inntektsmeldingId)

                Metrikk.tellUtsattOppgaveForkast()
                logger.debug("Endret oppgave: ${oppgave.inntektsmeldingId} til tilstand: ${Tilstand.Forkastet}")
            }

            (Tilstand.Utsatt to Handling.Opprett),
            (Tilstand.Forkastet to Handling.Opprett),
            -> {
                val inntektsmelding = inntektsmeldingService.hentInntektsmelding(oppgave.inntektsmeldingId)
                if (inntektsmelding != null) {
                    oppdaterOppgave(oppgave, gjelderSpeil, inntektsmelding)
                } else {
                    logger.error("Feil ved henting av inntektsmelding fra databasen for inntektsmelding-ID: ${oppgave.inntektsmeldingId}")
                    sikkerlogger.error("Fant ikke inntektsmelding for ID '${oppgave.inntektsmeldingId}'.")
                }
            }

            else -> {
                Metrikk.tellUtsattOppgaveIrrelevant()
                logger.info("Oppdatering på dokumentId: ${oppdatering.id} ikke relevant")
            }
        }
    }

    private fun oppdaterOppgave(
        oppgave: UtsattOppgaveEntitet,
        gjelderSpeil: Boolean,
        inntektsmelding: Inntektsmelding,
    ) {
        val gjelderUtland = behandlendeEnhetService.gjelderUtland(inntektsmelding.fnr)
        val behandlingsKategori = finnBehandlingsKategori(inntektsmelding, gjelderSpeil, gjelderUtland)
        if (behandlingsKategori != BehandlingsKategori.IKKE_FRAVAER) {
            val resultat = oppgaveService.opprettOppgaveIGosys(oppgave, behandlingsKategori, inntektsmelding)

            utsattOppgaveRepo.oppdaterGosysId(
                inntektsmeldingId = oppgave.inntektsmeldingId,
                gosysOppgaveId = resultat.oppgaveId,
                tilstand = Tilstand.Opprettet,
                gjelderSpeil = gjelderSpeil,
                gjelderUtbetalingBruker = resultat.utbetalingBruker,
            )

            Metrikk.tellUtsattOppgaveOpprett()
            logger.info(
                "Endret oppgave: ${oppgave.inntektsmeldingId} til tilstand: ${Tilstand.Opprettet} gosys oppgaveID: ${resultat.oppgaveId} duplikat? ${resultat.duplikat}",
            )
        } else {
            if (oppgave.tilstand == Tilstand.Utsatt) {
                utsattOppgaveRepo.oppdaterTilstandForkastet(oppgave.inntektsmeldingId)

                sikkerlogger.info(
                    "Endret oppgave: ${oppgave.inntektsmeldingId} til tilstand: ${Tilstand.Forkastet} pga behandlingskategori: $behandlingsKategori",
                )
            }

            logger.info("Oppgave blir ikke opprettet for inntektsmeldingId: ${oppgave.inntektsmeldingId}")
            sikkerlogger.info(
                "Oppgave blir ikke opprettet for inntektsmeldingId: ${oppgave.inntektsmeldingId}, har behandlingskategori: $behandlingsKategori",
            )
        }
    }
}

fun OppgaveService.opprettOppgaveIGosys(
    utsattOppgave: UtsattOppgaveEntitet,
    behandlingsKategori: BehandlingsKategori,
    inntektsmelding: Inntektsmelding,
): OppgaveResultat =
    runBlocking {
        opprettOppgave(
            journalpostId = utsattOppgave.journalpostId,
            aktoerId = inntektsmelding.aktorId,
            behandlingsKategori = behandlingsKategori,
            inntektsmelding = inntektsmelding,
        )
    }

class OppgaveOppdatering(
    val id: UUID,
    val handling: Handling,
    val timeout: LocalDateTime?,
    val oppdateringstype: OppdateringstypeDTO,
)

enum class Handling {
    Utsett,
    Opprett,
    Forkast,
}
