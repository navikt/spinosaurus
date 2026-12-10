package no.nav.hag.spinosaurus.service.oppgave

import no.nav.hag.spinosaurus.Metrikk
import no.nav.hag.spinosaurus.client.oppgave.lagInntektsmeldingOppgaveBeskrivelse
import no.nav.hag.spinosaurus.domain.BehandlingsKategori
import no.nav.hag.spinosaurus.domain.OppgaveResultat
import no.nav.hag.spinosaurus.domain.inntektsmelding.Inntektsmelding
import no.nav.hag.spinosaurus.exception.HentOppgaveException
import no.nav.hag.spinosaurus.exception.OpprettOppgaveException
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

class OppgaveService(
    val oppgaveClient: OppgaveClient,
) {
    private val logger = logger()
    private val sikkerlogger = sikkerLogger()

    private suspend fun hentOppgave(
        oppgavetype: String,
        journalpostId: String,
    ): OppgaveListeResponse =
        oppgaveClient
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

    private suspend fun hentHvisOppgaveFinnes(journalpostId: String): OppgaveResultat? {
        val oppgavetype = Oppgavetype.INNTEKTSMELDING
        try {
            val oppgaveResponse = hentOppgave(oppgavetype = oppgavetype, journalpostId = journalpostId)
            return oppgaveResponse.oppgaver
                .firstOrNull()
                ?.id
                ?.let { OppgaveResultat(oppgaveId = it, duplikat = true, utbetalingBruker = false) }
        } catch (ex: Exception) {
            "Feil ved sjekking av eksisterende oppgave".also {
                logger.error(it)
                sikkerlogger.error(it, ex)
            }
            throw HentOppgaveException(journalpostId, oppgavetype, ex)
        }
    }

    suspend fun opprettOppgave(
        journalpostId: String,
        aktoerId: String,
        behandlingsKategori: BehandlingsKategori,
        inntektsmelding: Inntektsmelding,
    ): OppgaveResultat {
        val eksisterendeOppgave = hentHvisOppgaveFinnes(journalpostId)
        Metrikk.tellOpprettOppgave(eksisterendeOppgave != null)
        if (eksisterendeOppgave != null) {
            logger.info("Det finnes allerede journalføringsoppgave for journalpost $journalpostId")
            return eksisterendeOppgave
        }

        logger.info("Oppretter oppgave for journalpost $journalpostId")
        sikkerlogger.info("Oppretter oppgave: ${behandlingsKategori.oppgaveBeskrivelse} for journalpost $journalpostId")

        val opprettOppgaveRequest =
            OpprettOppgaveRequest(
                aktoerId = aktoerId,
                journalpostId = journalpostId,
                behandlesAvApplikasjon = "FS22",
                beskrivelse = lagInntektsmeldingOppgaveBeskrivelse(behandlingsKategori, inntektsmelding),
                tema = Tema.SYK,
                oppgavetype = Oppgavetype.INNTEKTSMELDING,
                behandlingstype = behandlingsKategori.getBehandlingsType(),
                behandlingstema = behandlingsKategori.getBehandlingstema(),
                aktivDato = LocalDate.now(),
                fristFerdigstillelse = leggTilEnVirkeuke(LocalDate.now()),
                prioritet = Prioritet.NORM,
            )

        logger.info("Oppretter journalføringsoppgave")
        try {
            return OppgaveResultat(oppgaveClient.opprettOppgave(opprettOppgaveRequest).id, false, behandlingsKategori.getUtbetalingBruker())
        } catch (ex: Exception) {
            throw OpprettOppgaveException(journalpostId, ex)
        }
    }

    private fun leggTilEnVirkeuke(dato: LocalDate): LocalDate =
        when (dato.dayOfWeek) {
            DayOfWeek.SATURDAY -> dato.plusDays(9)
            DayOfWeek.SUNDAY -> dato.plusDays(8)
            else -> dato.plusDays(7)
        }
}
