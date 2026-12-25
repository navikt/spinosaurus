package no.nav.hag.spinosaurus.api

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.response.respond
import io.ktor.server.response.respondTextWriter
import io.ktor.server.routing.RoutingContext
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.prometheus.client.CollectorRegistry
import io.prometheus.client.exporter.common.TextFormat
import no.nav.hag.spinosaurus.consumer.KubernetesProbeManager
import no.nav.hag.spinosaurus.consumer.ProbeResult
import no.nav.hag.spinosaurus.consumer.ProbeState
import no.nav.helsearbeidsgiver.utils.log.logger
import no.nav.helsearbeidsgiver.utils.log.sikkerLogger
import java.util.Collections

fun Application.nais() {
    val logger = logger()
    val sikkerlogger = sikkerLogger()

    suspend fun RoutingContext.returnResultOfChecks(checkResults: ProbeResult) {
        val httpResult =
            if (checkResults.state == ProbeState.UN_HEALTHY) HttpStatusCode.InternalServerError else HttpStatusCode.OK
        checkResults.unhealthyComponents.forEach { r ->
            r.error?.also {
                logger.error("Helsesjekk feiler for ${r.componentName}")
                sikkerlogger.error("Helsesjekk feiler for ${r.componentName}", it)
            }
        }
        call.respond(httpResult, checkResults)
    }

    routing {
        get("/health/is-alive") {
            val checkResults = KubernetesProbeManager.runLivenessProbe()
            returnResultOfChecks(checkResults)
        }

        get("/health/is-ready") {
            val checkResults = KubernetesProbeManager.runReadynessProbe()
            returnResultOfChecks(checkResults)
        }

        get("/metrics") {
            val names =
                call.request.queryParameters
                    .getAll("name[]")
                    ?.toSet() ?: Collections.emptySet()
            call.respondTextWriter(ContentType.parse(TextFormat.CONTENT_TYPE_004)) {
                TextFormat.write004(this, CollectorRegistry.defaultRegistry.filteredMetricFamilySamples(names))
            }
        }

        get("/healthcheck") {
            val readyResults = KubernetesProbeManager.runReadynessProbe()
            val liveResults = KubernetesProbeManager.runLivenessProbe()
            val combinedResults =
                ProbeResult(
                    listOf(
                        liveResults.healthyComponents,
                        liveResults.unhealthyComponents,
                        readyResults.healthyComponents,
                        readyResults.unhealthyComponents,
                    ).flatten(),
                )

            returnResultOfChecks(combinedResults)
        }
    }
}
