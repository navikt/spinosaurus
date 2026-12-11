package no.nav.hag.spinosaurus.client

import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.apache5.Apache5
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.serialization.jackson.JacksonConverter
import io.ktor.serialization.jackson.jackson
import no.nav.hag.spinosaurus.json.customObjectMapper

fun createHttpClient(): HttpClient = HttpClient(Apache5) { configure() }

fun HttpClientConfig<*>.configure() {
    expectSuccess = true

    install(ContentNegotiation) {
        register(ContentType.Application.Json, JacksonConverter(customObjectMapper()))
        jackson {
            registerModule(JavaTimeModule())
        }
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
