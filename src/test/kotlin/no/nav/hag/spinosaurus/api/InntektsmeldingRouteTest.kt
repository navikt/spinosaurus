package no.nav.hag.spinosaurus.api

import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.jackson.jackson
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import io.mockk.every
import io.mockk.mockk
import no.nav.hag.spinosaurus.api.InntektsmeldingRefusjonskrav
import no.nav.hag.spinosaurus.api.RefusjonskravRequest
import no.nav.hag.spinosaurus.api.refusjonskrav
import no.nav.hag.spinosaurus.service.InntektsmeldingService
import no.nav.helsearbeidsgiver.utils.json.fromJson
import no.nav.helsearbeidsgiver.utils.json.serializer.list
import no.nav.helsearbeidsgiver.utils.json.toJson
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.UUID
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Refusjon as Refusjonskrav

class InntektsmeldingRouteTest {
    val inntektsmeldingService = mockk<InntektsmeldingService>(relaxed = true)

    private fun refusjonskravRequestJson(ider: Set<UUID>): String =
        RefusjonskravRequest(ider)
            .toJson(RefusjonskravRequest.serializer())
            .toString()

    @Test
    fun refusjonskravReturnerer200() {
        val a = UUID.randomUUID()
        val b = UUID.randomUUID()
        every { inntektsmeldingService.hentRefusjonskrav(setOf(a, b)) } returns
            listOf(
                InntektsmeldingRefusjonskrav(a, Refusjonskrav(100.0, emptyList())),
                InntektsmeldingRefusjonskrav(b, null),
            )
        testApplication {
            application {
                install(ContentNegotiation) { jackson { registerModule(JavaTimeModule()) } }
                routing { refusjonskrav(inntektsmeldingService) }
            }
            val response =
                client.post("/refusjonskrav") {
                    contentType(ContentType.Application.Json)
                    setBody(refusjonskravRequestJson(setOf(a, b)))
                }
            assertEquals(HttpStatusCode.OK, response.status)

            val responseBody = response.bodyAsText().fromJson(InntektsmeldingRefusjonskrav.serializer().list())

            responseBody.map { it.inntektsmeldingId } shouldContainExactly listOf(a, b)
            responseBody[0].refusjonskrav?.beloepPerMaaned shouldBe 100
            responseBody[1].refusjonskrav.shouldBeNull()
        }
    }

    @Test
    fun refusjonskravUgyldigUuidGir400() {
        testApplication {
            application {
                install(ContentNegotiation) { jackson { registerModule(JavaTimeModule()) } }
                routing { refusjonskrav(inntektsmeldingService) }
            }
            val response =
                client.post("/refusjonskrav") {
                    contentType(ContentType.Application.Json)
                    setBody("""{"inntektsmeldingIder":["ikke-en-uuid"]}""")
                }
            assertEquals(HttpStatusCode.BadRequest, response.status)
        }
    }

    @Test
    fun refusjonskravTomListeGir200MedTomListe() {
        every { inntektsmeldingService.hentRefusjonskrav(emptySet()) } returns emptyList()
        testApplication {
            application {
                install(ContentNegotiation) { jackson { registerModule(JavaTimeModule()) } }
                routing { refusjonskrav(inntektsmeldingService) }
            }
            val response =
                client.post("/refusjonskrav") {
                    contentType(ContentType.Application.Json)
                    setBody(refusjonskravRequestJson(emptySet()))
                }
            assertEquals(HttpStatusCode.OK, response.status)
            assertEquals("[]", response.bodyAsText().replace(Regex("\\s"), ""))
        }
    }
}
