package no.nav.hag.spinosaurus.consumer

import io.mockk.Runs
import io.mockk.clearAllMocks
import io.mockk.coEvery
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.verifySequence
import no.nav.hag.spinosaurus.mockAgp
import no.nav.hag.spinosaurus.mockAktoerId
import no.nav.hag.spinosaurus.mockAvsenderSystem
import no.nav.hag.spinosaurus.mockInntektsmelding
import no.nav.hag.spinosaurus.mockJournalpostId
import no.nav.hag.spinosaurus.producer.InntektsmeldingAivenProducer
import no.nav.hag.spinosaurus.service.InntektsmeldingService
import no.nav.hag.spinosaurus.service.UtsattOppgaveService
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Inntektsmelding
import no.nav.helsearbeidsgiver.pdl.PdlClient
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import java.util.UUID

class InntektsmeldingConsumerTest {
    val pdlClient = mockk<PdlClient>()
    val inntektsmeldingService = mockk<InntektsmeldingService>()
    val utsattOppgaveService = mockk<UtsattOppgaveService>()
    val inntektsmeldingAivenProducer = mockk<InntektsmeldingAivenProducer>()
    val consumer =
        InntektsmeldingConsumer(
            kafkaConsumerTestProps(),
            "helsearbeidsgiver.inntektsmelding",
            pdlClient,
            inntektsmeldingService,
            utsattOppgaveService,
            inntektsmeldingAivenProducer,
        )

    @BeforeEach
    fun setup() {
        clearAllMocks()
    }

    @Test
    fun `behandle med IM type Forespurt oppretter utsattOppgave med timeout inkludert forsinkelse og legger til IM på topic`() {
        val inntektsmelding = mockInntektsmelding()
        val journalpostId = mockJournalpostId()
        val aktoerId = mockAktoerId()

        coEvery { pdlClient.hentAktoerID(inntektsmelding.sykmeldt.fnr.verdi) } returns aktoerId
        every { inntektsmeldingService.lagreBehandling(inntektsmelding, aktoerId, journalpostId, any()) } just Runs
        every { utsattOppgaveService.opprett(inntektsmelding.id, journalpostId, inntektsmelding.sykmeldt.fnr, aktoerId, true) } just Runs
        every { inntektsmeldingAivenProducer.sendTilTopicForBruker(any()) } just Runs
        every { inntektsmeldingAivenProducer.sendTilTopicForVedtaksloesning(any()) } just Runs

        consumer.behandle(journalpostId, inntektsmelding)

        verifySequence {
            inntektsmeldingService.lagreBehandling(
                inntektsmeldingFraSimba = inntektsmelding,
                aktoerId = aktoerId,
                journalpostId = journalpostId,
                inntektsmeldingJson = any(),
            )

            utsattOppgaveService.opprett(
                inntektsmeldingId = inntektsmelding.id,
                journalpostId = journalpostId,
                fnr = inntektsmelding.sykmeldt.fnr,
                aktoerId = aktoerId,
                skalSendesTilSpleis = true,
            )

            inntektsmeldingAivenProducer.sendTilTopicForBruker(any())
            inntektsmeldingAivenProducer.sendTilTopicForVedtaksloesning(any())
        }
    }

    @ParameterizedTest
    @MethodSource("inntektsmeldingerSomIkkeSkalTilSpleis")
    fun `behandle med IM med type X oppretter utsattOppgave med timeout now og legger ikke IM på topic for vedtaksloesning`(im: Inntektsmelding) {
        val journalpostId = mockJournalpostId()
        val aktoerId = mockAktoerId()

        coEvery { pdlClient.hentAktoerID(im.sykmeldt.fnr.verdi) } returns aktoerId
        every { inntektsmeldingService.lagreBehandling(im, aktoerId, journalpostId, any()) } just Runs
        every { utsattOppgaveService.opprett(im.id, journalpostId, im.sykmeldt.fnr, aktoerId, false) } just Runs
        every { inntektsmeldingAivenProducer.sendTilTopicForBruker(any()) } just Runs

        consumer.behandle(journalpostId, im)

        verifySequence {
            utsattOppgaveService.opprett(
                inntektsmeldingId = im.id,
                journalpostId = journalpostId,
                fnr = im.sykmeldt.fnr,
                aktoerId = aktoerId,
                skalSendesTilSpleis = false,
            )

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
