package no.nav.hag.spinosaurus.domain.inntektsmelding

import io.kotest.matchers.shouldBe
import no.nav.hag.spinosaurus.mockInntektsmeldingSpino
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test

class InntektsmeldingKtTest {
    @Test
    fun `Skal være ulike`() {
        assertNotEquals(mockInntektsmeldingSpino().copy(aktorId = "abc"), mockInntektsmeldingSpino().copy(aktorId = "xyz"))
    }

    @Test
    fun `Skal være like`() {
        val imA = mockInntektsmeldingSpino()
        val imB =
            mockInntektsmeldingSpino().copy(
                fnr = imA.fnr,
                vedtaksperiodeId = imA.vedtaksperiodeId,
            )

        imA shouldBe imB
    }
}
