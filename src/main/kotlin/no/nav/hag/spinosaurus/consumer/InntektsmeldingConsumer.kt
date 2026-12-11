package no.nav.hag.spinosaurus.consumer

import kotlinx.coroutines.runBlocking
import no.nav.hag.spinosaurus.domain.inntektsmelding.Inntektsmelding
import no.nav.hag.spinosaurus.exception.FantIkkeAktoerException
import no.nav.hag.spinosaurus.mapping.mapInntektsmelding
import no.nav.hag.spinosaurus.mapping.mapInntektsmeldingKontrakt
import no.nav.hag.spinosaurus.producer.InntektsmeldingAivenProducer
import no.nav.hag.spinosaurus.repository.Tilstand
import no.nav.hag.spinosaurus.repository.UtsattOppgaveEntitet
import no.nav.hag.spinosaurus.service.InntektsmeldingService
import no.nav.hag.spinosaurus.service.UtsattOppgaveService
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.JournalfoertInntektsmelding
import no.nav.helsearbeidsgiver.pdl.PdlClient
import no.nav.helsearbeidsgiver.utils.json.fromJson
import no.nav.helsearbeidsgiver.utils.json.parseJson
import no.nav.helsearbeidsgiver.utils.json.toJson
import no.nav.helsearbeidsgiver.utils.json.toPretty
import no.nav.helsearbeidsgiver.utils.log.logger
import no.nav.helsearbeidsgiver.utils.log.sikkerLogger
import org.apache.kafka.clients.consumer.ConsumerRecord
import org.apache.kafka.clients.consumer.KafkaConsumer
import java.time.Duration
import java.time.LocalDateTime
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Inntektsmelding as InntektsmeldingSimba

const val OPPRETT_OPPGAVE_FORSINKELSE = 48L

class InntektsmeldingConsumer(
    props: Map<String, Any>,
    topicName: String,
    private val pdlClient: PdlClient,
    private val inntektsmeldingService: InntektsmeldingService,
    private val utsattOppgaveService: UtsattOppgaveService,
    private val inntektsmeldingAivenProducer: InntektsmeldingAivenProducer,
) : ReadynessComponent,
    LivenessComponent {
    private val logger = logger()
    private val sikkerLogger = sikkerLogger()

    private var isReady = false
    private var hasError = false
    private val consumer = KafkaConsumer<String, String>(props)

    init {
        logger.info("Lytter på topic '$topicName'.")
        consumer.subscribe(listOf(topicName))
    }

    fun start() {
        logger.info("Starter InntektsmeldingConsumer...")
        consumer.use {
            isReady = true
            while (!hasError) {
                it
                    .poll(Duration.ofMillis(100))
                    .forEach { record ->
                        try {
                            behandleRecord(record)
                            it.commitSync()
                        } catch (e: Throwable) {
                            sikkerLogger.error("InntektsmeldingConsumer: Klarte ikke behandle: ${record.value()}", e)
                            logger.error("InntektsmeldingConsumer: Klarte ikke behandle hendelse. Stopper lytting!")
                            hasError = true
                        }
                    }
            }
        }
    }

    fun stop() {
        consumer.close()
    }

    private fun behandleRecord(record: ConsumerRecord<String, String>) {
        val key = record.key()
        val json = record.value().parseJson()
        sikkerLogger.info("InntektsmeldingConsumer: Mottar record med key: $key fra Simba.\n${json.toPretty()}")
        logger.info("InntektsmeldingConsumer: Mottar record med key: $key fra Simba}")
        val meldingFraSimba = json.fromJson(JournalfoertInntektsmelding.serializer())

        val im = inntektsmeldingService.hentInntektsmelding(meldingFraSimba.inntektsmelding.id)
        if (im != null) {
            logger.info("InntektsmeldingConsumer: Behandler ikke ${meldingFraSimba.inntektsmelding.id}. Finnes allerede.")
        } else {
            behandle(meldingFraSimba.journalpostId, meldingFraSimba.inntektsmelding)
            logger.info("InntektsmeldingConsumer: Behandlet inntektsmelding med ID: ${meldingFraSimba.inntektsmelding.id}")
        }
    }

    fun behandle(
        journalpostId: String,
        inntektsmeldingFraSimba: InntektsmeldingSimba,
    ) {
        val aktoerId = hentAktoerIdFraPdl(inntektsmeldingFraSimba.sykmeldt.fnr.verdi)
        val arkivReferanse = "im_$journalpostId"
        val timeout =
            if (inntektsmeldingFraSimba.skalSendesTilSpleis()) {
                LocalDateTime.now().plusHours(OPPRETT_OPPGAVE_FORSINKELSE)
            } else {
                LocalDateTime.now() // opprett oppgave umiddelbart
            }

        val inntektsmelding = mapInntektsmelding(arkivReferanse, aktoerId, inntektsmeldingFraSimba)

        inntektsmeldingService.lagreBehandling(
            inntektsmeldingFraSimba = inntektsmeldingFraSimba,
            aktoerId = aktoerId,
            journalpostId = journalpostId,
            inntektsmeldingJson = inntektsmelding.toJson(Inntektsmelding.serializer()).toString(),
        )

        utsattOppgaveService.opprett(
            UtsattOppgaveEntitet(
                fnr = inntektsmeldingFraSimba.sykmeldt.fnr.verdi,
                aktørId = aktoerId,
                journalpostId = journalpostId,
                arkivreferanse = arkivReferanse,
                inntektsmeldingId = inntektsmeldingFraSimba.id,
                tilstand = Tilstand.Utsatt,
                timeout = timeout,
                gosysOppgaveId = null,
                oppdatert = null,
                speil = false,
                utbetalingBruker = false,
            ),
        )

        val mappedInntektsmelding =
            mapInntektsmeldingKontrakt(
                arbeidstakerAktoerId = aktoerId,
                arkivreferanse = arkivReferanse,
                inntektsmeldingId = inntektsmeldingFraSimba.id,
                inntektsmelding = inntektsmelding,
            )

        inntektsmeldingAivenProducer.sendTilTopicForBruker(mappedInntektsmelding)

        if (inntektsmeldingFraSimba.skalSendesTilSpleis()) {
            inntektsmeldingAivenProducer.sendTilTopicForVedtaksloesning(mappedInntektsmelding)
        }
    }

    private fun hentAktoerIdFraPdl(fnr: String): String {
        val aktoerId =
            runBlocking {
                pdlClient.hentAktoerID(fnr)
            }

        return if (aktoerId == null) {
            logger.error("Fant ikke aktør-ID.")
            sikkerLogger.error("Fant ikke aktør-ID for '$fnr'.")
            throw FantIkkeAktoerException(null)
        } else {
            aktoerId
        }
    }

    override suspend fun runReadynessCheck() {
        if (!isReady) {
            throw IllegalStateException("Lytting på hendelser er ikke klar ennå")
        }
    }

    override suspend fun runLivenessCheck() {
        if (hasError) {
            throw IllegalStateException("Det har oppstått en feil og slutter å lytte på hendelser")
        }
    }
}

fun InntektsmeldingSimba.skalSendesTilSpleis(): Boolean {
    val imType = this.type
    return when (imType) {
        is InntektsmeldingSimba.Type.Selvbestemt, is InntektsmeldingSimba.Type.Forespurt, is InntektsmeldingSimba.Type.ForespurtEkstern -> true
        is InntektsmeldingSimba.Type.Fisker, is InntektsmeldingSimba.Type.UtenArbeidsforhold, is InntektsmeldingSimba.Type.Behandlingsdager -> false
    }
}
