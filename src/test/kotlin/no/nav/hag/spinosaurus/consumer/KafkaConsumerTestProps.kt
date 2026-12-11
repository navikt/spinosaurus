package no.nav.hag.spinosaurus.consumer

import org.apache.kafka.clients.CommonClientConfigs
import org.apache.kafka.clients.consumer.ConsumerConfig

fun kafkaConsumerTestProps(): Map<String, Any> =
    consumerProps("test") +
        mapOf(
            CommonClientConfigs.BOOTSTRAP_SERVERS_CONFIG to "localhost:9092",
            ConsumerConfig.MAX_POLL_INTERVAL_MS_CONFIG to "30000",
        )
