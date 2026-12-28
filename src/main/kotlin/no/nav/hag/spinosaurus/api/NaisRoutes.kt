package no.nav.hag.spinosaurus.api

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.response.respond
import io.ktor.server.response.respondTextWriter
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.prometheus.client.CollectorRegistry
import io.prometheus.client.exporter.common.TextFormat
import no.nav.hag.spinosaurus.HealthStatus

fun Application.nais(health: List<HealthStatus>) {
    routing {
        get("/health/is-alive") {
            if (health.all { it.isAlive }) {
                call.respond(HttpStatusCode.OK, "Alive.")
            } else {
                call.respond(HttpStatusCode.InternalServerError, "Not alive.")
            }
        }

        get("/health/is-ready") {
            if (health.all { it.isReady }) {
                call.respond(HttpStatusCode.OK, "Ready.")
            } else {
                call.respond(HttpStatusCode.InternalServerError, "Not ready.")
            }
        }

        get("/metrics") {
            val names =
                call.request.queryParameters
                    .getAll("name[]")
                    ?.toSet()
                    .orEmpty()
            call.respondTextWriter(ContentType.parse(TextFormat.CONTENT_TYPE_004)) {
                TextFormat.write004(this, CollectorRegistry.defaultRegistry.filteredMetricFamilySamples(names))
            }
        }
    }
}
