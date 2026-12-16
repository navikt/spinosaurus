package no.nav.hag.spinosaurus.service.oppgave

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import no.nav.hag.spinosaurus.Metrikk
import no.nav.hag.spinosaurus.domain.BehandlingsKategori
import no.nav.hag.spinosaurus.domain.GosysOppgaveResultat
import no.nav.hag.spinosaurus.domain.inntektsmelding.Inntektsmelding
import no.nav.hag.spinosaurus.exception.HentOppgaveException
import no.nav.helsearbeidsgiver.oppgave.OppgaveClient
import no.nav.helsearbeidsgiver.oppgave.domain.HentOppgaverRequest
import no.nav.helsearbeidsgiver.oppgave.domain.OppgaveListeResponse
import no.nav.helsearbeidsgiver.oppgave.domain.Oppgavetype
import no.nav.helsearbeidsgiver.oppgave.domain.OpprettOppgaveRequest
import no.nav.helsearbeidsgiver.oppgave.domain.Prioritet
import no.nav.helsearbeidsgiver.oppgave.domain.Statuskategori
import no.nav.helsearbeidsgiver.oppgave.domain.Tema
import no.nav.helsearbeidsgiver.utils.log.logger
import no.nav.helsearbeidsgiver.utils.log.sikkerLogger
import java.time.DayOfWeek
import java.time.LocalDate

class GosysOppgaveService(
    private val gosysOppgaveClient: OppgaveClient,
) {
    private val logger = logger()
    private val sikkerLogger = sikkerLogger()

    private suspend fun hentOppgave(
        oppgavetype: String,
        journalpostId: String,
    ): OppgaveListeResponse =
        gosysOppgaveClient
            .hentOppgaver(
                HentOppgaverRequest(
                    oppgavetype = oppgavetype,
                    tema = Tema.SYK,
                    statuskategori = Statuskategori.AAPEN,
                    journalpostId = journalpostId,
                    sorteringsrekkefolge = "ASC",
                    sorteringsfelt = "FRIST",
                ),
            ).also { logger.info("Hentet oppgave for journalpostId {}", journalpostId) }

    private suspend fun hentHvisOppgaveFinnes(journalpostId: String): GosysOppgaveResultat? {
        val oppgavetype = Oppgavetype.INNTEKTSMELDING
        try {
            val oppgaveResponse = hentOppgave(oppgavetype = oppgavetype, journalpostId = journalpostId)
            return oppgaveResponse.oppgaver
                .firstOrNull()
                ?.id
                ?.let { GosysOppgaveResultat(oppgaveId = it, duplikat = true, utbetalingBruker = false) }
        } catch (ex: Exception) {
            "Feil ved sjekking av eksisterende oppgave".also {
                logger.error(it)
                sikkerLogger.error(it, ex)
            }
            throw HentOppgaveException(journalpostId, oppgavetype, ex)
        }
    }

    suspend fun opprettOppgave(
        journalpostId: String,
        aktoerId: String,
        behandlingsKategori: BehandlingsKategori,
        inntektsmelding: Inntektsmelding,
    ): GosysOppgaveResultat? {
        val eksisterendeOppgave = hentHvisOppgaveFinnes(journalpostId)
        Metrikk.tellOpprettOppgave(eksisterendeOppgave != null)
        if (eksisterendeOppgave != null) {
            logger.info("Det finnes allerede Gosys-oppgave for journalpost $journalpostId")
            return eksisterendeOppgave
        }

        val opprettOppgaveRequest =
            OpprettOppgaveRequest(
                aktoerId = aktoerId,
                journalpostId = journalpostId,
                behandlesAvApplikasjon = "FS22",
                beskrivelse = lagInntektsmeldingOppgaveBeskrivelse(behandlingsKategori, inntektsmelding),
                tema = Tema.SYK,
                oppgavetype = Oppgavetype.INNTEKTSMELDING,
                behandlingstype = behandlingsKategori.getBehandlingstype(),
                behandlingstema = behandlingsKategori.getBehandlingstema(),
                aktivDato = LocalDate.now(),
                fristFerdigstillelse = leggTilEnVirkeuke(LocalDate.now()),
                prioritet = Prioritet.NORM,
            )

        "Oppretter Gosys-oppgave.".also {
            logger.info(it)
            sikkerLogger.info(it)
        }

        return try {
            gosysOppgaveClient
                .opprettOppgave(opprettOppgaveRequest)
                .id
                .let {
                    GosysOppgaveResultat(
                        oppgaveId = it,
                        duplikat = false,
                        utbetalingBruker = behandlingsKategori.getUtbetalingBruker(),
                    )
                }
        } catch (e: Exception) {
            if (e is CancellationException) {
                currentCoroutineContext().ensureActive()
            }
            "Klarte ikke opprette Gosys-oppgave.".also {
                logger.error(it, e)
                sikkerLogger.error(it, e)
            }
            null
        }
    }

    private fun leggTilEnVirkeuke(dato: LocalDate): LocalDate =
        when (dato.dayOfWeek) {
            DayOfWeek.SATURDAY -> dato.plusDays(9)
            DayOfWeek.SUNDAY -> dato.plusDays(8)
            else -> dato.plusDays(7)
        }
}
