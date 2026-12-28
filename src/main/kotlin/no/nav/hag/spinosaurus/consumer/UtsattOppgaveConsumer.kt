package no.nav.hag.spinosaurus.consumer

import no.nav.hag.spinosaurus.HealthStatus
import no.nav.hag.spinosaurus.recurring.FeiletUtsattOppgaveMeldingProsessor
import no.nav.hag.spinosaurus.repository.DokumentType
import no.nav.hag.spinosaurus.repository.UtsattOppgaveDTO
import no.nav.hag.spinosaurus.service.UtsattOppgaveService
import no.nav.hag.utils.bakgrunnsjobb.Bakgrunnsjobb
import no.nav.hag.utils.bakgrunnsjobb.BakgrunnsjobbRepository
import no.nav.helsearbeidsgiver.utils.json.fromJson
import no.nav.helsearbeidsgiver.utils.log.MdcUtils
import no.nav.helsearbeidsgiver.utils.log.logger
import no.nav.helsearbeidsgiver.utils.log.sikkerLogger
import org.apache.kafka.clients.consumer.KafkaConsumer
import java.time.Duration
import java.time.LocalDateTime

class UtsattOppgaveConsumer(
    props: Map<String, Any>,
    topicName: String,
    private val bakgrunnsjobbRepo: BakgrunnsjobbRepository,
    private val utsattOppgaveService: UtsattOppgaveService,
) : HealthStatus() {
    private val logger = logger()
    private val sikkerLogger = sikkerLogger()

    private val consumer = KafkaConsumer<String, String>(props)

    init {
        logger.info("Lytter på topic '$topicName'.")
        consumer.subscribe(listOf(topicName))
    }

    fun start() {
        logger.info("Starter UtsattOppgaveConsumer...")
        consumer.use { con ->
            isReady = true
            while (isAlive) {
                val records = con.poll(Duration.ofMillis(1000))
                records.forEach { record ->
                    logger.info("Record offset: ${record.offset()}")
                    try {
                        val json: String = record.value()
                        MdcUtils.withCallId {
                            val utsattOppgaveDTO = json.fromJson(UtsattOppgaveDTO.serializer())
                            if (utsattOppgaveDTO.dokumentType == DokumentType.Inntektsmelding) {
                                behandle(utsattOppgaveDTO, json)
                            }
                        }
                        con.commitSync()
                    } catch (e: Throwable) {
                        "Klarte ikke behandle UtsattOppgave. Stopper lytting!".also {
                            logger.error(it)
                            sikkerLogger.error(it, e)
                        }
                        isAlive = false
                    }
                }
            }
        }
    }

    fun stop() {
        consumer.close()
    }

    fun behandle(
        hendelse: UtsattOppgaveDTO,
        json: String,
    ) {
        try {
            logger.info("Behandler UtsattOppgave...")
            utsattOppgaveService.behandleUtsattOppgave(
                hendelse.dokumentId,
                hendelse.oppdateringstype,
                hendelse.timeout,
            )
        } catch (_: Exception) {
            logger.info("Det oppstod en feil ved behandling av UtsattOppgave. Oppretter bakgrunnsjobb.")
            bakgrunnsjobbRepo.save(
                Bakgrunnsjobb(
                    type = FeiletUtsattOppgaveMeldingProsessor.JOB_TYPE,
                    kjoeretid = LocalDateTime.now().plusMinutes(30),
                    maksAntallForsoek = 10,
                    data = json,
                ),
            )
        }
    }
}
