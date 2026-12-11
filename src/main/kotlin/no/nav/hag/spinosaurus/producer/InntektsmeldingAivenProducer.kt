package no.nav.hag.spinosaurus.producer

import no.nav.helsearbeidsgiver.utils.json.parseJson
import no.nav.helsearbeidsgiver.utils.json.toPretty
import no.nav.helsearbeidsgiver.utils.log.logger
import no.nav.helsearbeidsgiver.utils.log.sikkerLogger
import no.nav.inntektsmelding.kontrakt.serde.JacksonJsonConfig
import no.nav.inntektsmeldingkontrakt.Inntektsmelding
import org.apache.kafka.clients.producer.KafkaProducer
import org.apache.kafka.clients.producer.ProducerRecord

private const val TOPIC_IM_VEDTAKSLOESNING = "helsearbeidsgiver.privat-sykepenger-inntektsmelding"
private const val TOPIC_IM_BRUKER = "helsearbeidsgiver.inntektsmelding-bruker"

class InntektsmeldingAivenProducer(
    producerProperties: Map<String, String>,
) {
    private val logger = logger()
    private val sikkerLogger = sikkerLogger()

    private val objectMapper = JacksonJsonConfig.opprettObjectMapper()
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
        val imJson = objectMapper.writeValueAsString(inntektsmelding)

        logger.info("Publiserer på '$topic' inntektsmelding med ID '${inntektsmelding.inntektsmeldingId}'.")
        sikkerLogger.info("Publiserer på '$topic':\n${imJson.parseJson().toPretty()}")

        kafkaProducer.send(
            ProducerRecord(
                topic,
                inntektsmelding.arbeidstakerFnr,
                imJson,
            ),
        )
    }
}
