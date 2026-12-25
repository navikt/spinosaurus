package no.nav.hag.spinosaurus.service

import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import kotlinx.serialization.json.jsonObject
import no.nav.hag.spinosaurus.api.InntektsmeldingRefusjonskrav
import no.nav.hag.spinosaurus.domain.inntektsmelding.Inntektsmelding
import no.nav.hag.spinosaurus.domain.inntektsmelding.Refusjon
import no.nav.hag.spinosaurus.mockInntektsmeldingSpino
import no.nav.hag.spinosaurus.repository.InntektsmeldingEntitet
import no.nav.hag.spinosaurus.repository.InntektsmeldingRepository
import no.nav.helsearbeidsgiver.utils.json.toJson
import no.nav.helsearbeidsgiver.utils.test.wrapper.genererGyldig
import no.nav.helsearbeidsgiver.utils.wrapper.Fnr
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.UUID

class InntektsmeldingServiceTest {
    private val repository = mockk<InntektsmeldingRepository>()
    private val service = InntektsmeldingService(repository)

    private val kjentId = UUID.randomUUID()
    private val ukjentId = UUID.randomUUID()

    @BeforeEach
    fun setup() {
        clearAllMocks()
    }

    @Test
    fun `hentInntektsmelding - inntektsmelding får fnr og aktør-ID fra entitetsobjektet`() {
        val imId = UUID.randomUUID()
        val lagretIm =
            mockInntektsmeldingSpino()
                .copy(
                    fnr = "mock-fnr",
                    aktorId = "mock-aktorId",
                )
        val lagretImUtenAktoerId =
            lagretIm
                .toJson(Inntektsmelding.serializer())
                .jsonObject
                .minus(Inntektsmelding::aktorId.name)
                .toJson()
        val imEntitet =
            InntektsmeldingEntitet(
                inntektsmeldingId = imId,
                fnr = Fnr.genererGyldig(),
                aktoerId = "aktoerId-4154",
                data = lagretImUtenAktoerId.toString(),
            )

        every { repository.hentInntektsmeldinger(setOf(imId)) } returns listOf(imEntitet)

        service.hentInntektsmelding(imId).shouldNotBeNull().also {
            it.fnr shouldBe imEntitet.fnr.verdi
            it.aktorId shouldBe imEntitet.aktoerId
            it.arkivRefereranse shouldBe lagretIm.arkivRefereranse
            it.mottattDato shouldBe lagretIm.mottattDato
        }
    }

    @Test
    fun `hentRefusjonskrav - ukjent id utelates og duplikate ider slaas sammen`() {
        val im =
            mockInntektsmeldingSpino().copy(
                refusjon = Refusjon(1000.0, null),
                endringerIRefusjon = emptyList(),
            )
        val entitet =
            InntektsmeldingEntitet(
                inntektsmeldingId = kjentId,
                aktoerId = "aktor",
                fnr = Fnr.genererGyldig(),
                data = im.toJson(Inntektsmelding.serializer()).toString(),
            )
        every { repository.hentInntektsmeldinger(setOf(kjentId, ukjentId)) } returns listOf(entitet)

        val resultat = service.hentRefusjonskrav(setOf(kjentId, ukjentId, kjentId))

        assertEquals(listOf(kjentId), resultat.map { it.inntektsmeldingId })
        assertEquals(1000.0, resultat[0].refusjonskrav?.beloepPerMaaned)
    }

    @Test
    fun `hentRefusjonskrav - inntektsmelding uten refusjon gir null refusjonskrav`() {
        val im = mockInntektsmeldingSpino().copy(refusjon = Refusjon(), endringerIRefusjon = emptyList())
        val imEntitet =
            InntektsmeldingEntitet(
                inntektsmeldingId = kjentId,
                fnr = Fnr.genererGyldig(),
                aktoerId = "aktoerId",
                data = im.toJson(Inntektsmelding.serializer()).toString(),
            )
        every { repository.hentInntektsmeldinger(setOf(kjentId)) } returns listOf(imEntitet)

        val resultat = service.hentRefusjonskrav(setOf(kjentId))

        assertEquals(listOf(InntektsmeldingRefusjonskrav(kjentId, null)), resultat)
    }

    @Test
    fun `hentRefusjonskrav - tom liste gir tom liste`() {
        every { repository.hentInntektsmeldinger(emptySet()) } returns emptyList()
        assertTrue(service.hentRefusjonskrav(emptySet()).isEmpty())
    }
}
