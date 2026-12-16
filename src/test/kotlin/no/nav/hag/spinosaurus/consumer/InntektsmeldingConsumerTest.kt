package no.nav.hag.spinosaurus.consumer

import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import no.nav.hag.spinosaurus.mockAgp
import no.nav.hag.spinosaurus.mockAvsenderSystem
import no.nav.hag.spinosaurus.mockInntektsmelding
import no.nav.hag.spinosaurus.producer.InntektsmeldingAivenProducer
import no.nav.hag.spinosaurus.service.InntektsmeldingService
import no.nav.hag.spinosaurus.service.UtsattOppgaveService
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Inntektsmelding
import no.nav.helsearbeidsgiver.pdl.PdlClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import java.time.LocalDateTime
import java.util.UUID

class InntektsmeldingConsumerTest {
    lateinit var consumer: InntektsmeldingConsumer
    val inntektsmeldingService: InntektsmeldingService = mockk(relaxed = true)
    val inntektsmeldingAivenProducer: InntektsmeldingAivenProducer = mockk(relaxed = true)
    val utsattOppgaveService: UtsattOppgaveService = mockk(relaxed = true)
    val pdlClient: PdlClient = mockk(relaxed = true)
    val topicName = "helsearbeidsgiver.inntektsmelding"
    val testNow: LocalDateTime = LocalDateTime.of(2025, 12, 5, 16, 45)

    @BeforeEach
    fun before() {
        consumer =
            InntektsmeldingConsumer(
                kafkaConsumerTestProps(),
                topicName,
                pdlClient,
                inntektsmeldingService,
                utsattOppgaveService,
                inntektsmeldingAivenProducer,
            )
        mockkStatic(LocalDateTime::class)
        every { LocalDateTime.now() } returns testNow
    }

    @AfterEach
    fun after() {
        unmockkStatic(LocalDateTime::class)
    }

    @Test
    fun `behandle med IM type Forespurt oppretter utsattOppgave med timeout inkludert forsinkelse og legger til IM på topic`() {
        val timeoutNowPlusForsinkelse = LocalDateTime.now().plusHours(OPPRETT_OPPGAVE_FORSINKELSE)
        val im = mockInntektsmelding()

        consumer.behandle("123456789", im)

        verify {
            utsattOppgaveService.opprett(
                any(),
                any(),
                im.sykmeldt.fnr,
                any(),
                match {
                    it.isEqual(timeoutNowPlusForsinkelse)
                },
            )
        }

        verify(exactly = 1) {
            inntektsmeldingAivenProducer.sendTilTopicForVedtaksloesning(any())
            inntektsmeldingAivenProducer.sendTilTopicForBruker(any())
        }
    }

    @ParameterizedTest
    @MethodSource("inntektsmeldingerSomIkkeSkalTilSpleis")
    fun `behandle med IM med type X oppretter utsattOppgave med timeout now og legger ikke IM på topic for vedtaksloesning`(im: Inntektsmelding) {
        val timeoutNow = LocalDateTime.now()

        consumer.behandle("123", im)

        verify {
            utsattOppgaveService.opprett(
                any(),
                any(),
                im.sykmeldt.fnr,
                any(),
                match {
                    it.isEqual(timeoutNow)
                },
            )
        }

        verify(exactly = 0) {
            inntektsmeldingAivenProducer.sendTilTopicForVedtaksloesning(any())
        }
        verify(exactly = 1) {
            inntektsmeldingAivenProducer.sendTilTopicForBruker(any())
        }
    }

    @Test
    fun `selvbestemt skal sendes til Spleis`() {
        val selvbestemt =
            mockInntektsmelding().copy(
                type =
                    Inntektsmelding.Type.Selvbestemt(UUID.randomUUID()),
            )

        assertTrue(selvbestemt.skalSendesTilSpleis())
    }

    @Test
    fun `fisker skal _ikke_ sendes til Spleis`() {
        val fisker =
            mockInntektsmelding().copy(
                type =
                    Inntektsmelding.Type.Fisker(UUID.randomUUID()),
            )

        assertFalse(fisker.skalSendesTilSpleis())
    }

    @Test
    fun `uten arbeidsforhold skal _ikke_ sendes til Spleis`() {
        val utenArbeidsforhold =
            mockInntektsmelding().copy(
                type =
                    Inntektsmelding.Type.UtenArbeidsforhold(UUID.randomUUID()),
            )

        assertFalse(utenArbeidsforhold.skalSendesTilSpleis())
    }

    @Test
    fun `behandlingsdager skal _ikke_ sendes til Spleis`() {
        val behandlingsdager =
            mockInntektsmelding().copy(
                type =
                    Inntektsmelding.Type.Behandlingsdager(UUID.randomUUID()),
            )

        assertFalse(behandlingsdager.skalSendesTilSpleis())
    }

    @Test
    fun `forespurt IM uten forespurt AGP skal sendes til Spleis`() {
        val imMedForespurtAgp =
            mockInntektsmelding().copy(
                type =
                    Inntektsmelding.Type.Forespurt(
                        id = UUID.randomUUID(),
                        erAgpForespurt = true,
                    ),
                agp = null,
            )

        assertTrue(imMedForespurtAgp.skalSendesTilSpleis())
    }

    @Test
    fun `forespurt IM med forespurt AGP skal sendes til Spleis`() {
        val imMedForespurtAgp =
            mockInntektsmelding().copy(
                type =
                    Inntektsmelding.Type.Forespurt(
                        id = UUID.randomUUID(),
                        erAgpForespurt = true,
                    ),
                agp = mockAgp(),
            )

        assertTrue(imMedForespurtAgp.skalSendesTilSpleis())
    }

    @Test
    fun `forespurt IM uten ikke-forespurt AGP skal sendes til Spleis`() {
        val imMedForespurtAgp =
            mockInntektsmelding().copy(
                type =
                    Inntektsmelding.Type.Forespurt(
                        id = UUID.randomUUID(),
                        erAgpForespurt = false,
                    ),
                agp = null,
            )

        assertTrue(imMedForespurtAgp.skalSendesTilSpleis())
    }

    @Test
    fun `forespurt IM med ikke-forespurt AGP skal sendes til Spleis`() {
        val imMedForespurtAgp =
            mockInntektsmelding().copy(
                type =
                    Inntektsmelding.Type.Forespurt(
                        id = UUID.randomUUID(),
                        erAgpForespurt = false,
                    ),
                agp = mockAgp(),
            )

        assertTrue(imMedForespurtAgp.skalSendesTilSpleis())
    }

    @Test
    fun `forespurt, ekstern IM uten forespurt AGP skal sendes til Spleis`() {
        val imMedForespurtAgp =
            mockInntektsmelding().copy(
                type =
                    Inntektsmelding.Type.ForespurtEkstern(
                        id = UUID.randomUUID(),
                        erAgpForespurt = true,
                        _avsenderSystem = mockAvsenderSystem(),
                    ),
                agp = null,
            )

        assertTrue(imMedForespurtAgp.skalSendesTilSpleis())
    }

    @Test
    fun `forespurt, ekstern IM med forespurt AGP skal sendes til Spleis`() {
        val imMedForespurtAgp =
            mockInntektsmelding().copy(
                type =
                    Inntektsmelding.Type.ForespurtEkstern(
                        id = UUID.randomUUID(),
                        erAgpForespurt = true,
                        _avsenderSystem = mockAvsenderSystem(),
                    ),
                agp = mockAgp(),
            )

        assertTrue(imMedForespurtAgp.skalSendesTilSpleis())
    }

    @Test
    fun `forespurt, ekstern IM uten ikke-forespurt AGP skal sendes til Spleis`() {
        val imMedForespurtAgp =
            mockInntektsmelding().copy(
                type =
                    Inntektsmelding.Type.ForespurtEkstern(
                        id = UUID.randomUUID(),
                        erAgpForespurt = false,
                        _avsenderSystem = mockAvsenderSystem(),
                    ),
                agp = null,
            )

        assertTrue(imMedForespurtAgp.skalSendesTilSpleis())
    }

    @Test
    fun `forespurt, ekstern IM med ikke-forespurt AGP skal sendes til Spleis`() {
        val imMedForespurtAgp =
            mockInntektsmelding().copy(
                type =
                    Inntektsmelding.Type.ForespurtEkstern(
                        id = UUID.randomUUID(),
                        erAgpForespurt = false,
                        _avsenderSystem = mockAvsenderSystem(),
                    ),
                agp = mockAgp(),
            )

        assertTrue(imMedForespurtAgp.skalSendesTilSpleis())
    }

    companion object {
        @JvmStatic
        fun inntektsmeldingerSomIkkeSkalTilSpleis(): Set<Inntektsmelding> =
            setOf(
                mockInntektsmelding().copy(type = Inntektsmelding.Type.Fisker(UUID.randomUUID())),
                mockInntektsmelding().copy(type = Inntektsmelding.Type.UtenArbeidsforhold(UUID.randomUUID())),
                mockInntektsmelding().copy(type = Inntektsmelding.Type.Behandlingsdager(UUID.randomUUID())),
            )
    }
}
