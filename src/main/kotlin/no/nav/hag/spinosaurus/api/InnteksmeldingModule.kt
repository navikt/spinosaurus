package no.nav.hag.spinosaurus.api

import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.authentication
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.swagger.swaggerUI
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import kotlinx.serialization.Serializable
import no.nav.hag.spinosaurus.Env
import no.nav.hag.spinosaurus.service.InntektsmeldingService
import no.nav.helsearbeidsgiver.utils.json.fromJson
import no.nav.helsearbeidsgiver.utils.json.jsonConfig
import no.nav.helsearbeidsgiver.utils.json.serializer.list
import no.nav.security.token.support.v3.IssuerConfig
import no.nav.security.token.support.v3.TokenSupportConfig
import no.nav.security.token.support.v3.tokenValidationSupport

fun Application.inntektsmeldingModule(inntektsmeldingService: InntektsmeldingService) {
    customAuthentication()

    install(ContentNegotiation) {
        json(jsonConfig)
    }

    routing {
        swaggerUI(path = "swagger", swaggerFile = "openapi/documentation.yaml")
        route("/api/v1") {
            authenticate {
                route("/inntektsmelding") {
                    hentInntektsmelding(inntektsmeldingService)
                    refusjonskrav(inntektsmeldingService)
                }
            }
        }
    }
}

private fun Application.customAuthentication() {
    val issuer = "hagproxy"
    val claimAzp = "azp"

    val config =
        TokenSupportConfig(
            IssuerConfig(
                name = issuer,
                discoveryUrl = Env.Auth.discoveryUrl,
                acceptedAudience = Env.Auth.acceptedAudience,
            ),
        )

    val allowList =
        Env.Auth.preauthorizedApps
            .fromJson(PreauthorizedApp.serializer().list())
            .map { it.clientId }

    authentication {
        tokenValidationSupport(
            config = config,
            additionalValidation = {
                val clientId =
                    it
                        .getClaims(issuer)
                        .getStringClaim(claimAzp)
                clientId in allowList
            },
        )
    }
}

@Serializable
private class PreauthorizedApp(
    val clientId: String,
)
