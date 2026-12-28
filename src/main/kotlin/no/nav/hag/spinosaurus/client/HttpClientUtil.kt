package no.nav.hag.spinosaurus.client

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.apache5.Apache5
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import no.nav.helsearbeidsgiver.utils.json.jsonConfig

fun createHttpClient(): HttpClient = HttpClient(Apache5) { configure() }

fun HttpClientConfig<*>.configure() {
    expectSuccess = true

    install(ContentNegotiation) {
        json(jsonConfig)
    }

    install(HttpRequestRetry) {
        retryOnException(
            maxRetries = 3,
            retryOnTimeout = true,
        )
        exponentialDelay()
    }

    install(HttpTimeout) {
        connectTimeoutMillis = 1000
        requestTimeoutMillis = 1000
        socketTimeoutMillis = 1000
    }
}
