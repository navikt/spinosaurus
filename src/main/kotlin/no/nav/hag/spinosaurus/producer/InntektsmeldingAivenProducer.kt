package no.nav.hag.spinosaurus.producer

import no.nav.hag.kontrakt.inntektsmelding.Inntektsmelding
import no.nav.helsearbeidsgiver.utils.json.toJson
import no.nav.helsearbeidsgiver.utils.json.toPretty
import no.nav.helsearbeidsgiver.utils.log.logger
import no.nav.helsearbeidsgiver.utils.log.sikkerLogger
import org.apache.kafka.clients.producer.KafkaProducer
import org.apache.kafka.clients.producer.ProducerRecord

private const val TOPIC_IM_VEDTAKSLOESNING = "helsearbeidsgiver.privat-sykepenger-inntektsmelding"
private const val TOPIC_IM_BRUKER = "helsearbeidsgiver.inntektsmelding-bruker"

class InntektsmeldingAivenProducer(
    producerProperties: Map<String, String>,
) {
    private val logger = logger()
    private val sikkerLogger = sikkerLogger()

    private val kafkaProducer = KafkaProducer<String, String>(producerProperties)

    fun sendTilTopicForVedtaksloesning(inntektsmelding: Inntektsmelding) {
        leggMottattInntektsmeldingPaaTopic(TOPIC_IM_VEDTAKSLOESNING, inntektsmelding)
    }

    fun sendTilTopicForBruker(inntektsmelding: Inntektsmelding) {
        leggMottattInntektsmeldingPaaTopic(TOPIC_IM_BRUKER, inntektsmelding)
    }

    private fun leggMottattInntektsmeldingPaaTopic(
        topic: String,
        inntektsmelding: Inntektsmelding,
    ) {
        val imJson = inntektsmelding.toJson(Inntektsmelding.serializer())

        logger.info("Publiserer på '$topic' inntektsmelding med ID '${inntektsmelding.inntektsmeldingId}'.")
        sikkerLogger.info("Publiserer på '$topic':\n${imJson.toPretty()}")

        kafkaProducer.send(
            ProducerRecord(
                topic,
                inntektsmelding.arbeidstakerFnr,
                imJson.toString(),
            ),
        )
    }
}
