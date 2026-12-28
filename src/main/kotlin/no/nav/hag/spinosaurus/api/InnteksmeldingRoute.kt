package no.nav.hag.spinosaurus.api

import io.ktor.http.HttpStatusCode
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.Serializable
import no.nav.hag.spinosaurus.mapping.mapInntektsmeldingKontrakt
import no.nav.hag.spinosaurus.service.InntektsmeldingService
import no.nav.helsearbeidsgiver.utils.log.logger
import no.nav.helsearbeidsgiver.utils.log.sikkerLogger
import java.util.UUID

fun Route.hentInntektsmelding(inntektsmeldingService: InntektsmeldingService) {
    get("/{inntektsmeldingId}") {
        val inntektsmeldingId =
            call.parameters["inntektsmeldingId"]
                ?.runCatching(UUID::fromString)
                ?.getOrNull()
                ?: throw IllegalArgumentException("Forventet inntektsmeldingId som path parameter")

        logger().debug("Fikk request om å hente inntektsmelding med id: $inntektsmeldingId")

        try {
            val inntektsmelding = inntektsmeldingService.hentInntektsmelding(inntektsmeldingId)
            if (inntektsmelding != null) {
                val mappedInntektsmelding =
                    mapInntektsmeldingKontrakt(
                        arbeidstakerAktoerId = inntektsmelding.aktorId,
                        inntektsmeldingId = inntektsmeldingId,
                        inntektsmelding = inntektsmelding,
                    )

                logger().debug("Henter inntektsmelding med arkivreferanse: ${inntektsmelding.arkivRefereranse}")

                call.respond(HttpStatusCode.OK, mappedInntektsmelding)
            } else {
                call.respond(
                    HttpStatusCode.NotFound,
                    ErrorResponse(HttpStatusCode.NotFound.value, "Inntektsmelding ikke funnet"),
                )
                return@get
            }
        } catch (e: Exception) {
            logger().error("Feil ved henting av inntektsmelding id $inntektsmeldingId (se securelogs for mer detaljer)")
            sikkerLogger().error("Fikk feil for inntektsmelding id $inntektsmeldingId - ${e.message}", e)
            call.respond(
                HttpStatusCode.InternalServerError,
                ErrorResponse(HttpStatusCode.InternalServerError.value, "Feil ved henting av inntektsmelding"),
            )
            if (e is CancellationException) {
                currentCoroutineContext().ensureActive()
            }
        }
    }
}

fun Route.refusjonskrav(inntektsmeldingService: InntektsmeldingService) {
    post("/refusjonskrav") {
        try {
            val request = call.receive<RefusjonskravRequest>()
            call.respond(HttpStatusCode.OK, inntektsmeldingService.hentRefusjonskrav(request.inntektsmeldingIder))
        } catch (_: BadRequestException) {
            call.respond(
                HttpStatusCode.BadRequest,
                ErrorResponse(HttpStatusCode.BadRequest.value, "Ugyldig request. Forventet liste med inntektsmelding-UUIDer"),
            )
        } catch (e: Exception) {
            logger().error("Feil ved henting av refusjonskrav (se securelogs for mer detaljer)")
            sikkerLogger().error("Feil ved henting av refusjonskrav - ${e.message}", e)
            call.respond(
                HttpStatusCode.InternalServerError,
                ErrorResponse(HttpStatusCode.InternalServerError.value, "Feil ved henting av refusjonskrav"),
            )
            if (e is CancellationException) {
                currentCoroutineContext().ensureActive()
            }
        }
    }
}

@Serializable
private data class ErrorResponse(
    val code: Int,
    val message: String,
)
