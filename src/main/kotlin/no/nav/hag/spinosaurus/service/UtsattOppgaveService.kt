package no.nav.hag.spinosaurus.service

import kotlinx.coroutines.runBlocking
import no.nav.hag.spinosaurus.Log
import no.nav.hag.spinosaurus.Metrikk
import no.nav.hag.spinosaurus.domain.BehandlingsKategori
import no.nav.hag.spinosaurus.domain.finnBehandlingsKategori
import no.nav.hag.spinosaurus.domain.inntektsmelding.Inntektsmelding
import no.nav.hag.spinosaurus.repository.Oppdateringstype
import no.nav.hag.spinosaurus.repository.Tilstand
import no.nav.hag.spinosaurus.repository.UtsattOppgaveEntitet
import no.nav.hag.spinosaurus.repository.UtsattOppgaveRepository
import no.nav.hag.spinosaurus.service.oppgave.GosysOppgaveService
import no.nav.helsearbeidsgiver.utils.log.MdcUtils
import no.nav.helsearbeidsgiver.utils.log.logger
import no.nav.helsearbeidsgiver.utils.log.sikkerLogger
import no.nav.helsearbeidsgiver.utils.wrapper.Fnr
import java.time.LocalDateTime
import java.util.UUID

const val OPPRETT_OPPGAVE_FORSINKELSE = 48L

class UtsattOppgaveService(
    private val utsattOppgaveRepo: UtsattOppgaveRepository,
    private val behandlendeEnhetService: BehandlendeEnhetService,
    private val gosysOppgaveService: GosysOppgaveService,
    private val inntektsmeldingService: InntektsmeldingService,
) {
    private val logger = this.logger()
    private val sikkerLogger = sikkerLogger()

    fun opprett(
        inntektsmeldingId: UUID,
        journalpostId: String,
        fnr: Fnr,
        aktoerId: String,
        skalSendesTilSpleis: Boolean,
    ) {
        val timeout =
            if (skalSendesTilSpleis) {
                LocalDateTime.now().plusHours(OPPRETT_OPPGAVE_FORSINKELSE)
            } else {
                LocalDateTime.now() // opprett oppgave umiddelbart
            }

        utsattOppgaveRepo.opprett(
            inntektsmeldingId = inntektsmeldingId,
            journalpostId = journalpostId,
            fnr = fnr,
            aktoerId = aktoerId,
            timeout = timeout,
        )
    }

    fun hentUtgaatteOppgaver(): List<UtsattOppgaveEntitet> = utsattOppgaveRepo.hentUtgaatteOppgaver()

    fun behandleUtsattOppgave(
        inntektsmeldingId: UUID,
        oppdateringstype: Oppdateringstype,
        timeout: LocalDateTime?,
    ) {
        MdcUtils.withLogFields(
            Log.klasse(this),
            Log.inntektsmeldingId(inntektsmeldingId),
        ) {
            val oppgave = utsattOppgaveRepo.hentOppgave(inntektsmeldingId)
            if (oppgave == null) {
                Metrikk.tellUtsattOppgaveUkjent()

                "Mottok oppdatering på ukjent oppgave.".also {
                    logger.info(it)
                    sikkerLogger.info(it)
                }
            } else {
                "Fant oppgave med tilstand '${oppgave.tilstand}'.".also {
                    logger.debug(it)
                    sikkerLogger.debug(it)
                }

                val handling = bestemHandling(oppgave.tilstand, oppdateringstype, timeout)

                behandle(oppgave, handling)
            }
        }
    }

    fun behandle(
        oppgave: UtsattOppgaveEntitet,
        handling: Handling,
    ) {
        when (handling) {
            is Handling.OpprettGosys,
            is Handling.OpprettGosysGjelderSpeil,
            is Handling.OpprettGosysTimeout,
            -> {
                val inntektsmelding = inntektsmeldingService.hentInntektsmelding(oppgave.inntektsmeldingId)
                if (inntektsmelding != null) {
                    ferdigstill(
                        oppgave = oppgave,
                        inntektsmelding = inntektsmelding,
                        gjelderSpeil = handling == Handling.OpprettGosysGjelderSpeil,
                        erTimeout = handling == Handling.OpprettGosysTimeout,
                    )
                } else {
                    "Fant ikke inntektsmelding i databasen.".also {
                        logger.error(it)
                        sikkerLogger.error(it)
                    }
                }
            }

            is Handling.Utsett -> {
                utsattOppgaveRepo.oppdaterTimeout(oppgave.inntektsmeldingId, handling.timeout)

                Metrikk.tellUtsattOppgaveUtsett()

                "Oppdaterte timeout til '${handling.timeout}'.".also {
                    logger.debug(it)
                    sikkerLogger.debug(it)
                }
            }

            is Handling.Forkast -> {
                utsattOppgaveRepo.oppdaterTilstandForkastet(oppgave.inntektsmeldingId)

                Metrikk.tellUtsattOppgaveForkast()

                "Forkastet utsatt oppgave.".also {
                    logger.debug(it)
                    sikkerLogger.debug(it)
                }
            }

            is Handling.Ignorer -> {
                Metrikk.tellUtsattOppgaveIrrelevant()

                "Oppdatering ikke relevant.".also {
                    logger.info(it)
                    sikkerLogger.info(it)
                }
            }
        }
    }

    private fun ferdigstill(
        oppgave: UtsattOppgaveEntitet,
        inntektsmelding: Inntektsmelding,
        gjelderSpeil: Boolean,
        erTimeout: Boolean,
    ) {
        val gjelderUtland = behandlendeEnhetService.gjelderUtland(inntektsmelding.fnr)

        val behandlingskategori =
            finnBehandlingsKategori(
                inntektsmelding = inntektsmelding,
                speilRelatert = gjelderSpeil,
                gjelderUtland = gjelderUtland,
            )
        if (behandlingskategori != BehandlingsKategori.IKKE_FRAVAER) {
            val resultat =
                runBlocking {
                    gosysOppgaveService.opprettOppgave(
                        journalpostId = oppgave.journalpostId,
                        aktoerId = inntektsmelding.aktorId,
                        behandlingsKategori = behandlingskategori,
                        inntektsmelding = inntektsmelding,
                    )
                }

            if (erTimeout) {
                "Opprettet Gosys-oppgave pga. timeout.".also {
                    logger.info(it)
                    sikkerLogger.info(it)
                }
            }

            utsattOppgaveRepo.oppdaterGosysId(
                inntektsmeldingId = oppgave.inntektsmeldingId,
                gosysOppgaveId = resultat.oppgaveId,
                tilstand = if (erTimeout) Tilstand.OpprettetTimeout else Tilstand.Opprettet,
                gjelderSpeil = gjelderSpeil,
                gjelderUtbetalingBruker = resultat.utbetalingBruker,
            )

            Metrikk.tellUtsattOppgaveOpprett(erTimeout)
        } else {
            if (oppgave.tilstand == Tilstand.Utsatt) {
                utsattOppgaveRepo.oppdaterTilstandForkastet(oppgave.inntektsmeldingId)
            }

            "Oppretter ikke Gosys-oppgave".also {
                logger.info("$it.")
                sikkerLogger.info("$it pga. behandlingskategori '$behandlingskategori'.")
            }
        }
    }
}

private fun bestemHandling(
    tilstand: Tilstand,
    oppdateringstype: Oppdateringstype,
    timeout: LocalDateTime?,
): Handling =
    when (tilstand to oppdateringstype) {
        (Tilstand.Utsatt to Oppdateringstype.Opprett),
        (Tilstand.Forkastet to Oppdateringstype.Opprett),
        -> {
            Handling.OpprettGosys
        }

        (Tilstand.Utsatt to Oppdateringstype.OpprettSpeilRelatert),
        (Tilstand.Forkastet to Oppdateringstype.OpprettSpeilRelatert),
        -> {
            Handling.OpprettGosysGjelderSpeil
        }

        (Tilstand.Utsatt to Oppdateringstype.Utsett) -> {
            require(timeout != null) {
                "Timeout på utsettelse mangler."
            }
            Handling.Utsett(timeout)
        }

        (Tilstand.Utsatt to Oppdateringstype.Ferdigbehandlet) -> {
            Handling.Forkast
        }

        else -> {
            Handling.Ignorer
        }
    }

sealed class Handling {
    data object OpprettGosys : Handling()

    data object OpprettGosysGjelderSpeil : Handling()

    data object OpprettGosysTimeout : Handling()

    data class Utsett(
        val timeout: LocalDateTime,
    ) : Handling()

    data object Forkast : Handling()

    data object Ignorer : Handling()
}
